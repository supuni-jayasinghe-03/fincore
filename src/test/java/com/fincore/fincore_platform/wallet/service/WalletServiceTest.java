package com.fincore.fincore_platform.wallet.service;

import com.fincore.fincore_platform.account.entity.Account;
import com.fincore.fincore_platform.account.entity.AccountStatus;
import com.fincore.fincore_platform.account.entity.AccountType;
import com.fincore.fincore_platform.common.exception.InvalidOperationException;
import com.fincore.fincore_platform.ledger.repository.LedgerRepository;
import com.fincore.fincore_platform.wallet.dto.MoneyRequest;
import com.fincore.fincore_platform.wallet.dto.TransferRequest;
import com.fincore.fincore_platform.wallet.dto.WalletResponse;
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
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private LedgerRepository ledgerRepository;



    @InjectMocks
    private WalletService walletService;

    private Wallet buildWallet(UUID externalId, BigDecimal balance, String currency) {
        Account account = Account.builder()
                .id(1L)
                .externalId(UUID.randomUUID())
                .accountType(AccountType.SAVINGS)
                .status(AccountStatus.ACTIVE)
                .build();

        return Wallet.builder()
                .id(1L)
                .externalId(externalId)
                .account(account)
                .currency(currency)
                .balance(balance)
                .version(0L)
                .status(WalletStatus.ACTIVE)
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now())
                .build();
    }

    @Nested
    @DisplayName("deposit")
    class Deposit {

        @Test
        @DisplayName("should deposit and update balance")
        void shouldDeposit() {
            UUID walletId = UUID.randomUUID();
            Wallet wallet = buildWallet(walletId, new BigDecimal("10.0000"), "USD");

            when(walletRepository.findByExternalIdForUpdate(walletId))
                    .thenReturn(Optional.of(wallet));

            when(walletRepository.save(any(Wallet.class))).thenReturn(wallet);

            MoneyRequest request = MoneyRequest.builder()
                    .amount(new BigDecimal("5.0000"))
                    .description("Test deposit")
                    .build();

            WalletResponse response = walletService.deposit(walletId, request);

            assertThat(response.getBalance())
                    .isEqualByComparingTo(new BigDecimal("15.0000"));
            verify(ledgerRepository).save(any());
        }

        @Test
        @DisplayName("should reject deposit to suspended wallet")
        void shouldRejectDepositToSuspendedWallet() {
            UUID walletId = UUID.randomUUID();
            Wallet wallet = buildWallet(walletId, new BigDecimal("100.0000"), "USD");
            wallet.setStatus(WalletStatus.SUSPEND);

            when(walletRepository.findByExternalIdForUpdate(walletId))
                    .thenReturn(Optional.of(wallet));

            MoneyRequest request = MoneyRequest.builder()
                    .amount(new BigDecimal("50.0000"))
                    .build();

            assertThatThrownBy(() -> walletService.deposit(walletId, request))
                    .isInstanceOf(InvalidOperationException.class)
                    .hasMessageContaining("SUSPEND");
        }
    }

    @Nested
    @DisplayName("withdraw")
    class Withdraw {

        @Test
        @DisplayName("should withdraw and update balance")
        void shouldWithdraw() {
            UUID walletId = UUID.randomUUID();
            Wallet wallet = buildWallet(walletId, new BigDecimal("100.0000"), "USD");

            when(walletRepository.findByExternalIdForUpdate(walletId))
                    .thenReturn(Optional.of(wallet));
            when(walletRepository.save(any(Wallet.class))).thenReturn(wallet);

            MoneyRequest request = MoneyRequest.builder()
                    .amount(new BigDecimal("30.0000"))
                    .description("Test withdrawal")
                    .build();

            WalletResponse response = walletService.withdraw(walletId, request);

            assertThat(response.getBalance())
                    .isEqualByComparingTo(new BigDecimal("70.0000"));
        }

        @Test
        @DisplayName("should reject withdrawal exceeding balance")
        void shouldRejectInsufficientFunds() {
            UUID walletId = UUID.randomUUID();
            Wallet wallet = buildWallet(walletId, new BigDecimal("50.0000"), "USD");

            when(walletRepository.findByExternalIdForUpdate(walletId))
                    .thenReturn(Optional.of(wallet));

            MoneyRequest request = MoneyRequest.builder()
                    .amount(new BigDecimal("100.0000"))
                    .build();

            assertThatThrownBy(() -> walletService.withdraw(walletId, request))
                    .isInstanceOf(InvalidOperationException.class)
                    .hasMessageContaining("Insufficient funds");
        }
    }

    @Nested
    @DisplayName("transfer")
    class Transfer {

        @Test
        @DisplayName("should reject transfer to same wallet")
        void shouldRejectSameWalletTransfer() {
            UUID walletId = UUID.randomUUID();

            TransferRequest request = TransferRequest.builder()
                    .sourceWalletId(walletId)
                    .targetWalletId(walletId)
                    .amount(new BigDecimal("50.0000"))
                    .build();

            assertThatThrownBy(() -> walletService.transfer(request))
                    .isInstanceOf(InvalidOperationException.class)
                    .hasMessageContaining("same wallet");
        }

        @Test
        @DisplayName("should reject cross-currency transfer")
        void shouldRejectCrossCurrencyTransfer() {
            UUID sourceId = UUID.randomUUID();
            UUID targetId = UUID.randomUUID();

            // Ensure consistent lock ordering
            UUID firstId = sourceId.compareTo(targetId) < 0 ? sourceId : targetId;
            UUID secondId = sourceId.compareTo(targetId) < 0 ? targetId : sourceId;

            Wallet first = buildWallet(firstId,
                    new BigDecimal("100.0000"),
                    firstId.equals(sourceId) ? "USD" : "EUR");
            Wallet second = buildWallet(secondId,
                    new BigDecimal("100.0000"),
                    secondId.equals(sourceId) ? "USD" : "EUR");

            when(walletRepository.findByExternalIdForUpdate(firstId))
                    .thenReturn(Optional.of(first));
            when(walletRepository.findByExternalIdForUpdate(secondId))
                    .thenReturn(Optional.of(second));

            TransferRequest request = TransferRequest.builder()
                    .sourceWalletId(sourceId)
                    .targetWalletId(targetId)
                    .amount(new BigDecimal("50.0000"))
                    .build();

            assertThatThrownBy(() -> walletService.transfer(request))
                    .isInstanceOf(InvalidOperationException.class)
                    .hasMessageContaining("different currencies");
        }
    }

}
