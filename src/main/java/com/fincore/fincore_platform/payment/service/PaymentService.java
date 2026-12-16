package com.fincore.fincore_platform.payment.service;

import com.fincore.fincore_platform.common.exception.InvalidOperationException;
import com.fincore.fincore_platform.common.exception.ResourceNotFoundException;
import com.fincore.fincore_platform.common.metrics.PaymentMetrics;
import com.fincore.fincore_platform.ledger.entity.EntryType;
import com.fincore.fincore_platform.ledger.entity.LedgerEntry;
import com.fincore.fincore_platform.ledger.repository.LedgerRepository;
import com.fincore.fincore_platform.outbox.service.OutboxService;
import com.fincore.fincore_platform.payment.dto.PaymentRequest;
import com.fincore.fincore_platform.payment.dto.PaymentResponse;
import com.fincore.fincore_platform.payment.entity.Payment;
import com.fincore.fincore_platform.payment.entity.PaymentStatus;
import com.fincore.fincore_platform.payment.entity.PaymentType;
import com.fincore.fincore_platform.payment.repository.PaymentRepository;
import com.fincore.fincore_platform.wallet.entity.Wallet;
import com.fincore.fincore_platform.wallet.entity.WalletStatus;
import com.fincore.fincore_platform.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final WalletRepository walletRepository;
    private final LedgerRepository ledgerRepository;
    private final OutboxService outboxService;
    private final PaymentMetrics paymentMetrics;

    @Transactional
    public PaymentResponse processPayment(PaymentRequest request) {

        // 1. Idempotency check
        Optional<Payment> existingPayment = paymentRepository.findByIdempotencyKey(request.getIdempotencyKey());

        if (existingPayment.isPresent()) {
            log.info("Duplicate payment request with idempotency key: {}", request.getIdempotencyKey());
            return mapToResponse(existingPayment.get());
        }

        // 2. Validate and lock wallets
        Wallet sourceWallet = findWalletByExternalIdForUpdate(request.getSourceWalletId(), "Source");
        validateWalletActive(sourceWallet, "Source");

        Wallet targetWallet = null;
        if (request.getPaymentType() == PaymentType.TRANSFER) {
            if (request.getTargetWalletId() == null) {
                throw new InvalidOperationException(
                        "Target wallet is required for transfers");
            }
            targetWallet = findWalletByExternalIdForUpdate(request.getTargetWalletId(), "Target");
            validateWalletActive(targetWallet, "Target");

            if (!sourceWallet.getCurrency().equals(targetWallet.getCurrency())) {
                throw new InvalidOperationException(
                        "Currency mismatch: source=" + sourceWallet.getCurrency()
                                + ", target=" + targetWallet.getCurrency());
            }
        }

        // 3. Create payment record in PENDING
        Payment payment = Payment.builder()
                .idempotencyKey(request.getIdempotencyKey())
                .sourceWallet(sourceWallet)
                .targetWallet(targetWallet)
                .paymentType(request.getPaymentType())
                .amount(request.getAmount())
                .currency(sourceWallet.getCurrency())
                .description(request.getDescription())
                .build();

        payment = paymentRepository.save(payment);
        paymentMetrics.incrementPaymentsCreated();

        // 4. Execute payment
        try {
            payment.setStatus(PaymentStatus.PROCESSING);
            paymentRepository.save(payment);

            UUID transactionId = UUID.randomUUID();

            switch (request.getPaymentType()) {
                case DEPOSIT -> executeDeposit(sourceWallet, request.getAmount(), transactionId);
                case WITHDRAWAL -> executeWithdrawal(sourceWallet, request.getAmount(), transactionId);
                case TRANSFER -> executeTransfer(sourceWallet, targetWallet, request.getAmount(), transactionId);
            }

            // 5. Mark as completed
            payment.setStatus(PaymentStatus.COMPLETED);
            payment.setTransactionId(transactionId);
            payment.setCompletedAt(OffsetDateTime.now(Clock.systemUTC()));
            paymentRepository.save(payment);
            paymentMetrics.incrementPaymentsCompleted();

            // 6. Write outbox event (same transaction
            Map<String, Object> eventPayload = buildEventPayload(payment);

            outboxService.saveEvent(
                    "Payment",
                    payment.getExternalId().toString(),
                    "PAYMENT_COMPLETED",
                    eventPayload
            );

            log.info("Payment {} completed: {} {} {} from wallet {}",
                    payment.getExternalId(), request.getPaymentType(),
                    request.getAmount(), sourceWallet.getCurrency(),
                    sourceWallet.getExternalId());

        } catch (InvalidOperationException e) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(e.getMessage());
            payment.setCompletedAt(OffsetDateTime.now(Clock.systemUTC()));
            paymentRepository.save(payment);
            paymentMetrics.incrementPaymentsFailed();

            // Write failure event to outbox
            Map<String, Object> eventPayload = buildEventPayload(payment);
            eventPayload.put("failureReason", e.getMessage());
            outboxService.saveEvent(
                    "Payment",
                    payment.getExternalId().toString(),
                    "PAYMENT_FAILED",
                    eventPayload
            );

            log.warn("Payment {} failed: {}", payment.getExternalId(), e.getMessage());
        }

        return mapToResponse(payment);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPayment(UUID externalId) {
        Payment payment = paymentRepository.findByExternalId(externalId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment not found: " + externalId));
        return mapToResponse(payment);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByIdempotencyKey(String idempotencyKey) {
        Payment payment = paymentRepository.findByIdempotencyKey(idempotencyKey)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment not found with key: " + idempotencyKey));
        return mapToResponse(payment);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> getPaymentsByWallet(UUID walletExternalId, Pageable pageable) {
        return paymentRepository.findBySourceWalletExternalId(walletExternalId, pageable)
                .map(this::mapToResponse);
    }

    // Money executions
    private void executeDeposit(Wallet wallet, BigDecimal amount, UUID transactionId) {
        BigDecimal newBalance = wallet.getBalance().add(amount);
        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        createLedgerEntry(wallet, transactionId, EntryType.CREDIT,
                amount, newBalance, "Payment deposit");
    }

    private void executeWithdrawal(Wallet wallet, BigDecimal amount, UUID transactionId) {
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new InvalidOperationException(
                    "Insufficient funds. Available: " + wallet.getBalance()
                            + " " + wallet.getCurrency());
        }

        BigDecimal newBalance = wallet.getBalance().subtract(amount);
        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        createLedgerEntry(wallet, transactionId, EntryType.DEBIT,
                amount, newBalance, "Payment withdrawal");
    }

    private void executeTransfer(Wallet source, Wallet target, BigDecimal amount, UUID transactionId) {
        if (source.getBalance().compareTo(amount) < 0) {
            throw new InvalidOperationException(
                    "Insufficient funds. Available: " + source.getBalance()
                            + " " + source.getCurrency());
        }

        BigDecimal sourceNewBalance = source.getBalance().subtract(amount);
        BigDecimal targetNewBalance = target.getBalance().add(amount);

        source.setBalance(sourceNewBalance);
        target.setBalance(targetNewBalance);

        walletRepository.save(source);
        walletRepository.save(target);

        createLedgerEntry(source, transactionId, EntryType.DEBIT,
                amount, sourceNewBalance, "Transfer out");
        createLedgerEntry(target, transactionId, EntryType.CREDIT,
                amount, targetNewBalance, "Transfer in");

    }


    private Wallet findWalletByExternalIdForUpdate (UUID walletId, String label) {
        return walletRepository.findByExternalIdForUpdate(walletId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        label + " wallet not found: " + walletId));
    }

    private void createLedgerEntry(Wallet wallet, UUID transactionId,
                                   EntryType entryType, BigDecimal amount,
                                   BigDecimal balanceAfter, String description) {
        LedgerEntry entry = LedgerEntry.builder()
                .transactionId(transactionId)
                .wallet(wallet)
                .entryType(entryType)
                .amount(amount)
                .balanceAfter(balanceAfter)
                .currency(wallet.getCurrency())
                .description(description)
                .referenceType("PAYMENT")
                .build();

        ledgerRepository.save(entry);
    }


    private void validateWalletActive(Wallet wallet, String label) {
        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new InvalidOperationException(
                    label + " wallet " + wallet.getExternalId() + " is "
                    + wallet.getStatus());
        }
    }

    private Map<String, Object> buildEventPayload(Payment payment) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("paymentId", payment.getExternalId().toString());
        payload.put("idempotencyKey", payment.getIdempotencyKey());
        payload.put("paymentType", payment.getPaymentType().name());
        payload.put("amount", payment.getAmount().toString());
        payload.put("currency", payment.getCurrency());
        payload.put("status", payment.getStatus().name());
        payload.put("sourceWalletId", payment.getSourceWallet().getExternalId().toString());
        if (payment.getTargetWallet() != null) {
            payload.put("targetWalletId", payment.getTargetWallet().getExternalId().toString());
        }
        if (payment.getTransactionId() != null) {
            payload.put("transactionId", payment.getTransactionId().toString());
        }
        return payload;
    }

    private PaymentResponse mapToResponse(Payment payment) {
        return PaymentResponse.builder()
                .id(payment.getExternalId())
                .idempotencyKey(payment.getIdempotencyKey())
                .sourceWalletId(payment.getSourceWallet().getExternalId())
                .targetWalletId(payment.getTargetWallet() != null
                        ? payment.getTargetWallet().getExternalId() : null)
                .paymentType(payment.getPaymentType())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .status(payment.getStatus())
                .failureReason(payment.getFailureReason())
                .description(payment.getDescription())
                .transactionId(payment.getTransactionId())
                .createdAt(payment.getCreatedAt())
                .completedAt(payment.getCompletedAt())
                .build();
    }

}
