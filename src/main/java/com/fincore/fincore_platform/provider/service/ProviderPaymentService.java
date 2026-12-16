package com.fincore.fincore_platform.provider.service;

import com.fincore.fincore_platform.common.exception.InvalidOperationException;
import com.fincore.fincore_platform.payment.entity.Payment;
import com.fincore.fincore_platform.payment.entity.PaymentStatus;
import com.fincore.fincore_platform.payment.repository.PaymentRepository;
import com.fincore.fincore_platform.provider.client.PaymentProviderClient;
import com.fincore.fincore_platform.provider.dto.ProviderPaymentRequest;
import com.fincore.fincore_platform.provider.dto.ProviderPaymentResponse;
import com.fincore.fincore_platform.wallet.entity.Wallet;
import com.fincore.fincore_platform.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProviderPaymentService {

    private final PaymentProviderClient providerClient;
    private final PaymentRepository paymentRepository;
    private final WalletRepository walletRepository;

    // SUBMIT PAYMENT TO PROVIDER
    @Transactional
    public ProviderPaymentResponse submitToProvider(Payment payment){
        log.info("Submitting payment {} to provider", payment.getExternalId());

        // 1. Mark payment as PROCESSING
        payment.setStatus(PaymentStatus.PROCESSING);
        paymentRepository.save(payment);

        // 2. Call the provider
        ProviderPaymentRequest request = ProviderPaymentRequest.builder()
                .referenceId(payment.getExternalId().toString())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .paymentMethod("CARD")
                .description("FinCore Payment " + payment.getExternalId())
                .idempotencyKey(payment.getIdempotencyKey())
                .build();

        ProviderPaymentResponse response;
        try {
            response = providerClient.processPayment(request);
        } catch (Exception e) {
            // Provider call failed completely - compensate
            log.error("Provider call failed for payment {}: {}", payment.getExternalId(), e.getMessage());
            handleProviderFailure(payment, e.getMessage());
            throw new InvalidOperationException("Payment provider unavailable: " + e.getMessage());
        }

        // 3. Handle the response
        handleProviderResponse(payment, response);
        return response;
    }

    // HANDLE PROVIDER RESPONSE
    @Transactional
    public void handleProviderResponse(Payment payment, ProviderPaymentResponse response) {
        String providerStatus = response.getStatus();

        switch (providerStatus) {
            case "COMPLETED" -> {
                payment.setStatus(PaymentStatus.COMPLETED);
                payment.setCompletedAt(OffsetDateTime.now(Clock.systemUTC()));
                log.info("Payment {} completed by provider", payment.getExternalId());
            }
            case "PROCESSING" -> {
                payment.setStatus(PaymentStatus.PROCESSING);
                payment.setProviderReference(response.getProviderId());
                log.info("Payment {} is being processed by provider. Provider ID: {}",
                        payment.getExternalId(), response.getProviderId());
            }
            case "FAILED" -> {
                handleProviderFailure(payment, response.getFailureReason());
            }
            default -> {
                log.warn("Unknown provider status: {} for payment {}",
                        providerStatus, payment.getExternalId());
                payment.setStatus(PaymentStatus.PROCESSING);
            }
        }

        paymentRepository.save(payment);
    }

    // HANDLE WEBHOOK CALLBACK
    @Transactional
    public void handleWebhookEvent(String eventType, String referenceId, String failureReason) {
        Payment payment = paymentRepository.findByExternalId(
                        java.util.UUID.fromString(referenceId))
                .orElse(null);

        if (payment == null) {
            log.warn("Webhook received for unknown payment: {}", referenceId);
            return;
        }

        // Idempotency — don't process if already in terminal state
        if (payment.getStatus() == PaymentStatus.COMPLETED ||
                payment.getStatus() == PaymentStatus.FAILED) {
            log.info("Webhook ignored — payment {} already in terminal state: {}",
                    referenceId, payment.getStatus());
            return;
        }

        switch (eventType) {
            case "payment.completed" -> {
                payment.setStatus(PaymentStatus.COMPLETED);
                payment.setCompletedAt(OffsetDateTime.now(Clock.systemUTC()));
                log.info("Payment {} completed via webhook", referenceId);
            }
            case "payment.failed" -> {
                handleProviderFailure(payment, failureReason);
                log.info("Payment {} failed via webhook: {}", referenceId, failureReason);
            }
            case "payment.reversed" -> {
                payment.setStatus(PaymentStatus.FAILED);
                payment.setFailureReason("REVERSED_BY_PROVIDER");
                log.warn("Payment {} reversed by provider", referenceId);
            }
            default -> log.warn("Unknown webhook event type: {}", eventType);
        }

        paymentRepository.save(payment);
    }

    // COMPENSATING ACTION (SAGA)
    private void handleProviderFailure(Payment payment, String reason) {
        payment.setStatus(PaymentStatus.FAILED);
        payment.setFailureReason(reason);

        // Compensating action: reverse the wallet debit if funds were reversed
        if (payment.getSourceWallet() != null) {
            try {
                reverseWalletDebit(payment);
                log.info("Reversed wallet debit for failed payment {}",
                        payment.getExternalId());
            } catch (Exception e) {
                log.error("CRITICAL: Failed to reverse wallet debit for payment {}. " +
                        "Manual intervention required.", payment.getExternalId(), e);
                // This would trigger an alert in production
            }
        }
    }

    private void reverseWalletDebit(Payment payment) {
        Wallet wallet = payment.getSourceWallet();

        if (wallet != null) {
            wallet.setBalance(wallet.getBalance().add(payment.getAmount()));
            walletRepository.save(wallet);
            log.info("Wallet {} balance restored by {} for failed payment",
                    wallet.getExternalId(), payment.getAmount());
        }
    }
}
