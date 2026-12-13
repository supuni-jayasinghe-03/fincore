package com.fincore.fincore_platform.payment.service;

import com.fincore.fincore_platform.account.entity.Account;
import com.fincore.fincore_platform.account.entity.AccountStatus;
import com.fincore.fincore_platform.account.entity.AccountType;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private WalletRepository walletRepository;
    @Mock
    private LedgerRepository ledgerRepository;
    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private PaymentService paymentService;

    private Wallet buildWallet(UUID id, BigDecimal balance) {
        Account account = Account.builder()
                .id(1L).externalId(UUID.randomUUID())
                .accountType(AccountType.SAVINGS).status(AccountStatus.ACTIVE)
                .build();
        return Wallet.builder()
                .id(1L).externalId(id).account(account)
                .currency("USD").balance(balance)
                .version(0L).status(WalletStatus.ACTIVE)
                .createdAt(OffsetDateTime.now()).updatedAt(OffsetDateTime.now())
                .build();
    }

    @Nested
    @DisplayName("Idempotency")
    class Idempotency {

        @Test
        @DisplayName("should return existing payment for duplicate idempotency key")
        void shouldReturnExistingForDuplicate() {

            String key = "test-key-123";
            UUID walletId = UUID.randomUUID();
            Wallet wallet = buildWallet(walletId, new BigDecimal("500.0000"));

            Payment existing = Payment.builder()
                    .id(1L).externalId(UUID.randomUUID())
                    .idempotencyKey(key).sourceWallet(wallet)
                    .paymentType(PaymentType.DEPOSIT)
                    .amount(new BigDecimal("100.0000"))
                    .currency("USD").status(PaymentStatus.COMPLETED)
                    .createdAt(OffsetDateTime.now())
                    .build();

            when(paymentRepository.findByIdempotencyKey(key))
                    .thenReturn(Optional.of(existing));

            PaymentRequest request = PaymentRequest.builder()
                    .idempotencyKey(key)
                    .sourceWalletId(walletId)
                    .paymentType(PaymentType.DEPOSIT)
                    .amount(new BigDecimal("100.0000"))
                    .build();

            PaymentResponse response = paymentService.processPayment(request);

            assertThat(response.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
            // Wallet should not have been touched
            verify(walletRepository, never()).findByExternalIdForUpdate(any());
        }
    }

    @Nested
    @DisplayName("Deposit")
    class Deposit {

        @Test
        @DisplayName("should process deposit and create outbox event")
        void shouldProcessDeposit() {
            UUID walletId = UUID.randomUUID();
            Wallet wallet = buildWallet(walletId, new BigDecimal("500.0000"));

            when(paymentRepository.findByIdempotencyKey(any()))
                    .thenReturn(Optional.empty());
            when(walletRepository.findByExternalIdForUpdate(walletId))
                    .thenReturn(Optional.of(wallet));
            when(paymentRepository.save(any(Payment.class)))
                    .thenAnswer(inv -> {
                        Payment p = inv.getArgument(0);
                        if (p.getId() == null) p.setId(1L);
                        if (p.getExternalId() == null) p.setExternalId(UUID.randomUUID());
                        return p;
                    });
            when(ledgerRepository.save(any(LedgerEntry.class)))
                    .thenAnswer(inv -> {
                        LedgerEntry l = inv.getArgument(0);
                        if (l.getId() == null) l.setId(1L);
                        if (l.getExternalId() == null) l.setExternalId(UUID.randomUUID());
                        return l;
                    });

            PaymentRequest request = PaymentRequest.builder()
                    .idempotencyKey(UUID.randomUUID().toString())
                    .sourceWalletId(walletId)
                    .paymentType(PaymentType.DEPOSIT)
                    .amount(new BigDecimal("100.0000"))
                    .description("Test deposit")
                    .build();

            PaymentResponse response = paymentService.processPayment(request);

            assertThat(response.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
            assertThat(wallet.getBalance()).isEqualByComparingTo(new BigDecimal("600.0000"));
            verify(outboxService).saveEvent(eq("Payment"), any(), eq("PAYMENT_COMPLETED"), any());
        }
    }

    @Nested
    @DisplayName("Withdrawal")
    class Withdraw {

        @Test
        @DisplayName("should fail with insufficient funds and write failure event")
        void shouldFailInsufficientFunds() {
            UUID walletId = UUID.randomUUID();
            Wallet wallet = buildWallet(walletId, new BigDecimal("30.0000"));

            when(paymentRepository.findByIdempotencyKey(any()))
                    .thenReturn(Optional.empty());
            when(walletRepository.findByExternalIdForUpdate(walletId))
                    .thenReturn(Optional.of(wallet));
            when(paymentRepository.save(any(Payment.class)))
                    .thenAnswer(inv -> {
                        Payment p = inv.getArgument(0);
                        if (p.getId() == null) p.setId(1L);
                        if (p.getExternalId() == null) p.setExternalId(UUID.randomUUID());
                        return p;
                    });

            PaymentRequest request = PaymentRequest.builder()
                    .idempotencyKey(UUID.randomUUID().toString())
                    .sourceWalletId(walletId)
                    .paymentType(PaymentType.WITHDRAWAL)
                    .amount(new BigDecimal("100.0000"))
                    .description("Test withdraw")
                    .build();

            PaymentResponse response = paymentService.processPayment(request);

            assertThat(response.getStatus()).isEqualTo(PaymentStatus.FAILED);
            assertThat(response.getFailureReason()).contains("Insufficient funds");
            verify(outboxService).saveEvent(eq("Payment"), any(), eq("PAYMENT_FAILED"), any());
        }
    }
}
