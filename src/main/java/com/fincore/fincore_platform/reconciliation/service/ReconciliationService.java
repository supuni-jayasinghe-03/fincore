package com.fincore.fincore_platform.reconciliation.service;

import com.fincore.fincore_platform.common.exception.ResourceNotFoundException;
import com.fincore.fincore_platform.ledger.repository.LedgerRepository;
import com.fincore.fincore_platform.reconciliation.dto.ReconciliationResultResponse;
import com.fincore.fincore_platform.reconciliation.dto.ReconciliationRunResponse;
import com.fincore.fincore_platform.reconciliation.entity.*;
import com.fincore.fincore_platform.reconciliation.repository.ReconciliationRunRepository;
import com.fincore.fincore_platform.wallet.entity.Wallet;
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
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReconciliationService {

    private final WalletRepository walletRepository;
    private final LedgerRepository ledgerRepository;
    private final ReconciliationRunRepository reconciliationRunRepository;

    // FULL RECONCILIATION - all wallets
    @Transactional
    public ReconciliationRunResponse reconcileAll() {
        log.info("Starting full reconciliation run");

        List<Wallet> wallets = walletRepository.findAll();

        ReconciliationRun run = ReconciliationRun.builder()
                .runType(ReconciliationRunType.FULL)
                .totalWallets(wallets.size())
                .build();

        run = reconciliationRunRepository.save(run);

        reconcileWallets(run, wallets);

        run.setStatus(ReconciliationRunStatus.COMPLETED);
        run.setCompletedAt(OffsetDateTime.now(Clock.systemUTC()));
        reconciliationRunRepository.save(run);

        log.info("Full reconciliation completed: {} wallets checked, {} matched, {} mismatched",
                run.getTotalWallets(), run.getMatchedCount(), run.getMismatchedCount());

        return mapToRunResponse(run);
    }

    // SINGLE WALLET RECONCILIATION
    @Transactional
    public ReconciliationRunResponse reconcileWallet(UUID walletExternalId) {
        Wallet wallet = walletRepository.findByExternalId(walletExternalId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Wallet not found: " + walletExternalId));

        log.info("Starting single wallet reconciliation for {}", walletExternalId);

        ReconciliationRun run = ReconciliationRun.builder()
                .runType(ReconciliationRunType.WALLET)
                .totalWallets(1)
                .build();

        run = reconciliationRunRepository.save(run);

        reconcileWallets(run, List.of(wallet));

        run.setStatus(ReconciliationRunStatus.COMPLETED);
        run.setCompletedAt(OffsetDateTime.now(Clock.systemUTC()));
        reconciliationRunRepository.save(run);

        return mapToRunResponse(run);
    }

    // SCHEDULED RECONCILIATION
    @Transactional
    public ReconciliationRunResponse scheduledReconciliation() {
        log.info("Starting scheduled reconciliation run");

        List<Wallet> wallets = walletRepository.findAll();

        ReconciliationRun run = ReconciliationRun.builder()
                .runType(ReconciliationRunType.SCHEDULED)
                .totalWallets(wallets.size())
                .build();

        run = reconciliationRunRepository.save(run);

        try {
            reconcileWallets(run, wallets);
            run.setStatus(ReconciliationRunStatus.COMPLETED);
        } catch (Exception e) {
            run.setStatus(ReconciliationRunStatus.FAILED);
            log.error("Scheduled reconciliation failed", e);
        }

        run.setCompletedAt(OffsetDateTime.now(Clock.systemUTC()));
        reconciliationRunRepository.save(run);

        // Log alert if mismatches found
        if (run.getMismatchedCount() > 0 || run.getMissingCount() > 0) {
            log.error("RECONCILIATION ALERT: {} mismatches, {} missing entries detected",
                    run.getMismatchedCount(), run.getMissingCount());
        }

        return mapToRunResponse(run);
    }

    // QUERY
    @Transactional(readOnly = true)
    public ReconciliationRunResponse getReconciliationRun(UUID externalId) {
        ReconciliationRun run = reconciliationRunRepository.findByExternalId(externalId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Reconciliation run not found: " + externalId));
        return mapToRunResponse(run);
    }

    @Transactional(readOnly = true)
    public Page<ReconciliationRunResponse> getReconciliationHistory(Pageable pageable) {
        return reconciliationRunRepository.findAllOrderByStartedAtDesc(pageable)
                .map(this::mapToRunResponseWithoutResults);
    }

    // CORE RECONCILIATION LOGIC
    private void reconcileWallets(ReconciliationRun run, List<Wallet> wallets) {
        for (Wallet wallet: wallets) {
            ReconciliationResultStatus status;
            BigDecimal walletBalance = wallet.getBalance();
            BigDecimal ledgerBalance = ledgerRepository.calculateBalanceByWalletId(wallet.getId());

            if (ledgerBalance == null) {
                ledgerBalance = BigDecimal.ZERO;
            }

            BigDecimal difference = walletBalance.subtract(ledgerBalance);
            String details;

            if (difference.compareTo(BigDecimal.ZERO) == 0) {
                // Perfect match
                status = ReconciliationResultStatus.MATCHED;
                details = "Wallet balance matchers ledger sum";
                run.setMatchedCount(run.getMatchedCount() + 1);
            } else if (walletBalance.compareTo(BigDecimal.ZERO) > 0 && ledgerBalance.compareTo(BigDecimal.ZERO) == 0) {
                // Wallet has money but no ledger entries
                status = ReconciliationResultStatus.MISSING_ENTRIES;
                details = "Wallet has balance " + walletBalance
                        + " but no ledger entries found";
                run.setMissingCount(run.getMissingCount() + 1);
            } else if (walletBalance.compareTo(BigDecimal.ZERO) == 0 && ledgerBalance.compareTo(BigDecimal.ZERO) != 0) {
                // Wallet is zero but ledger says otherwise
                status = ReconciliationResultStatus.UNEXPECTED_ENTRIES;
                details = "Wallet balance is zero but ledger calculates "
                        + ledgerBalance;
                run.setUnexpectedCount(run.getUnexpectedCount() + 1);
            } else {
                // Both have values but they don't match
                status = ReconciliationResultStatus.MISMATCHED;
                details = "Wallet balance: " + walletBalance
                        + ", Ledger balance: " + ledgerBalance
                        + ", Difference: " + difference;
                run.setMismatchedCount(run.getMismatchedCount() + 1);
            }

            ReconciliationResult result = ReconciliationResult.builder()
                    .run(run)
                    .walletId(wallet.getId())
                    .walletExternalId(wallet.getExternalId())
                    .currency(wallet.getCurrency())
                    .walletBalance(walletBalance)
                    .ledgerBalance(ledgerBalance)
                    .difference(difference)
                    .status(status)
                    .details(details)
                    .build();

            run.getResults().add(result);

            if (status != ReconciliationResultStatus.MATCHED) {
                log.warn("Reconciliation {} for wallet {}: {} — {}",
                        status, wallet.getExternalId(), details, wallet.getCurrency());
            }
        }
    }

    // Mappers
    private ReconciliationRunResponse mapToRunResponse(ReconciliationRun run) {
        List<ReconciliationResultResponse> results = run.getResults().stream()
                .map(this::mapToResultResponse)
                .collect(Collectors.toList());

        return ReconciliationRunResponse.builder()
                .id(run.getExternalId())
                .runType(run.getRunType())
                .status(run.getStatus())
                .totalWallets(run.getTotalWallets())
                .matchedCount(run.getMatchedCount())
                .mismatchedCount(run.getMismatchedCount())
                .missingCount(run.getMissingCount())
                .unexpectedCount(run.getUnexpectedCount())
                .startedAt(run.getStartedAt())
                .completedAt(run.getCompletedAt())
                .results(results)
                .build();
    }

    private ReconciliationRunResponse mapToRunResponseWithoutResults(ReconciliationRun run) {
        return ReconciliationRunResponse.builder()
                .id(run.getExternalId())
                .runType(run.getRunType())
                .status(run.getStatus())
                .totalWallets(run.getTotalWallets())
                .matchedCount(run.getMatchedCount())
                .mismatchedCount(run.getMismatchedCount())
                .missingCount(run.getMissingCount())
                .unexpectedCount(run.getUnexpectedCount())
                .startedAt(run.getStartedAt())
                .completedAt(run.getCompletedAt())
                .build();
    }


    private ReconciliationResultResponse mapToResultResponse(ReconciliationResult result) {
        return ReconciliationResultResponse.builder()
                .walletId(result.getWalletExternalId())
                .currency(result.getCurrency())
                .walletBalance(result.getWalletBalance())
                .ledgerBalance(result.getLedgerBalance())
                .difference(result.getDifference())
                .status(result.getStatus())
                .details(result.getDetails())
                .build();
    }
}
