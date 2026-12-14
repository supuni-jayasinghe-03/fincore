package com.fincore.fincore_platform.reconciliation.service;

import com.fincore.fincore_platform.account.entity.Account;
import com.fincore.fincore_platform.account.entity.AccountStatus;
import com.fincore.fincore_platform.account.entity.AccountType;
import com.fincore.fincore_platform.ledger.repository.LedgerRepository;
import com.fincore.fincore_platform.reconciliation.dto.ReconciliationRunResponse;
import com.fincore.fincore_platform.reconciliation.entity.ReconciliationResultStatus;
import com.fincore.fincore_platform.reconciliation.entity.ReconciliationRun;
import com.fincore.fincore_platform.reconciliation.repository.ReconciliationRunRepository;
import com.fincore.fincore_platform.wallet.entity.Wallet;
import com.fincore.fincore_platform.wallet.entity.WalletStatus;
import com.fincore.fincore_platform.wallet.repository.WalletRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReconciliationServiceTest {

    @Mock
    private WalletRepository walletRepository;
    @Mock
    private LedgerRepository ledgerRepository;
    @Mock
    private ReconciliationRunRepository reconciliationRunRepository;

    @InjectMocks
    private ReconciliationService reconciliationService;

    private Wallet buildWallet(BigDecimal balance) {
        Account account = Account.builder()
                .id(1L).externalId(UUID.randomUUID())
                .accountType(AccountType.SAVINGS).status(AccountStatus.ACTIVE)
                .build();
        return Wallet.builder()
                .id(1L).externalId(UUID.randomUUID()).account(account)
                .currency("USD").balance(balance)
                .version(0L).status(WalletStatus.ACTIVE)
                .createdAt(OffsetDateTime.now()).updatedAt(OffsetDateTime.now())
                .build();
    }

    @Test
    @DisplayName("should return MATCHED when wallet balance equals ledger sum")
    void shouldMatchWhenBalancesEqual() {
        Wallet wallet = buildWallet(new BigDecimal("500.0000"));

        when(walletRepository.findAll()).thenReturn(List.of(wallet));
        when(ledgerRepository.calculateBalanceByWalletId(wallet.getId()))
                .thenReturn(new BigDecimal("500.0000"));
        when(reconciliationRunRepository.save(any(ReconciliationRun.class)))
                .thenAnswer(inv -> {
                    ReconciliationRun r = inv.getArgument(0);
                    if (r.getId() ==  null) r.setId(1L);
                    return r;
                });

        ReconciliationRunResponse response = reconciliationService.reconcileAll();

        assertThat(response.getMatchedCount()).isEqualTo(1);
        assertThat(response.getMismatchedCount()).isZero();
        assertThat(response.getResults().getFirst().getStatus()).isEqualTo(ReconciliationResultStatus.MATCHED);
    }

    @Test
    @DisplayName("should return MISMATCHED when wallet balance differs from ledger")
    void shouldDetectMismatch() {
        Wallet wallet = buildWallet(new BigDecimal("500.0000"));

        when(walletRepository.findAll()).thenReturn(List.of(wallet));
        when(ledgerRepository.calculateBalanceByWalletId(wallet.getId()))
                .thenReturn(new BigDecimal("450.0000"));
        when(reconciliationRunRepository.save(any(ReconciliationRun.class)))
                .thenAnswer(inv -> {
                    ReconciliationRun r = inv.getArgument(0);
                    if (r.getId() == null) r.setId(1L);
                    return r;
                });

        ReconciliationRunResponse response = reconciliationService.reconcileAll();

        assertThat(response.getMismatchedCount()).isEqualTo(1);
        assertThat(response.getResults().getFirst().getStatus())
                .isEqualTo(ReconciliationResultStatus.MISMATCHED);
        assertThat(response.getResults().getFirst().getDifference())
                .isEqualByComparingTo(new BigDecimal("50.0000"));
    }

    @Test
    @DisplayName("should return MISSING_ENTRIES when wallet has balance but no ledger entries")
    void shouldDetectMissingEntries() {
        Wallet wallet = buildWallet(new BigDecimal("200.0000"));

        when(walletRepository.findAll()).thenReturn(List.of(wallet));
        when(ledgerRepository.calculateBalanceByWalletId(wallet.getId()))
                .thenReturn(BigDecimal.ZERO);
        when(reconciliationRunRepository.save(any(ReconciliationRun.class)))
                .thenAnswer(inv -> {
                    ReconciliationRun r = inv.getArgument(0);
                    if (r.getId() == null) r.setId(1L);
                    return r;
                });

        ReconciliationRunResponse response = reconciliationService.reconcileAll();

        assertThat(response.getMissingCount()).isEqualTo(1);
        assertThat(response.getResults().getFirst().getStatus())
                .isEqualTo(ReconciliationResultStatus.MISSING_ENTRIES);
    }
}
