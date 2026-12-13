package com.fincore.fincore_platform.wallet.service;

import com.fincore.fincore_platform.account.entity.Account;
import com.fincore.fincore_platform.account.entity.AccountStatus;
import com.fincore.fincore_platform.account.service.AccountService;
import com.fincore.fincore_platform.common.exception.InvalidOperationException;
import com.fincore.fincore_platform.common.exception.ResourceNotFoundException;
import com.fincore.fincore_platform.ledger.entity.EntryType;
import com.fincore.fincore_platform.ledger.entity.LedgerEntry;
import com.fincore.fincore_platform.ledger.repository.LedgerRepository;
import com.fincore.fincore_platform.wallet.dto.*;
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
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;
    private final LedgerRepository ledgerRepository;
    private final AccountService accountService;

    // WALLER CRUD

    @Transactional
    public WalletResponse createWallet(WalletRequest request) {
        Account account = accountService.findByExternalId(request.getAccountId());

        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidOperationException(
                    "Cannot create wallet for a " + account.getStatus() + " account");
        }

        String currency = request.getCurrency().toUpperCase();

        if (walletRepository.existsByAccountIdAndCurrency(account.getId(), currency)){
            throw new InvalidOperationException(
                    "Wallet with currency " + currency + " already exists for this account");
        }

        Wallet wallet = Wallet.builder()
                .account(account)
                .currency(currency)
                .build();

        Wallet saved = walletRepository.save(wallet);
        log.info("Created {} wallet {} for account {}",
                currency, saved.getExternalId(), account.getExternalId());
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public WalletResponse getWallet(UUID externalId) {
        Wallet wallet = findByExternalId(externalId);
        return mapToResponse(wallet);
    }

    @Transactional(readOnly = true)
    public Page<WalletResponse> getWalletsByAccount(UUID accountExternalId, Pageable pageable) {
        return walletRepository.findByAccountExternalId(accountExternalId, pageable)
                .map(this::mapToResponse);
    }

    // MONEY OPERATIONS

    @Transactional
    public WalletResponse deposit(UUID walletExternalId, MoneyRequest request) {
        Wallet wallet = findByExternalIdForUpdate(walletExternalId);

        validateWalletActive(wallet);

        BigDecimal amount = request.getAmount();
        BigDecimal newBalance = wallet.getBalance().add(amount);

        // Update wallet balance
        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        // Create ledger entry - CREDIT increases the wallet
        UUID transactionId = UUID.randomUUID();
        createLedgerEntry(wallet, transactionId, EntryType.CREDIT, request,
                newBalance, "DEPOSIT", null);

        log.info("Deposited {} {} to wallet {}. New balance: {}",
                amount, wallet.getCurrency(), walletExternalId, newBalance);

        return mapToResponse(wallet);
    }

    @Transactional
    public WalletResponse withdraw(UUID walletExternalId, MoneyRequest request) {
        Wallet wallet = findByExternalIdForUpdate(walletExternalId);

        validateWalletActive(wallet);

        BigDecimal amount = request.getAmount();

        // Check sufficient funds
        validateBalance(wallet, amount);

        BigDecimal newBalance = wallet.getBalance().subtract(amount);

        // Update wallet balance
        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        // Create ledger entry - DEBIT decreases the wallet
        UUID transactionId = UUID.randomUUID();
        createLedgerEntry(wallet, transactionId, EntryType.DEBIT, request,
                newBalance, "WITHDRAWAL", null);

        log.info("Withdrew {} {} from wallet {}. New balance: {}",
                amount, wallet.getCurrency(), walletExternalId, newBalance);

        return mapToResponse(wallet);
    }

    @Transactional
    public TransferResponse transfer(TransferRequest request) {
        validateWalletsForTransfer(request.getSourceWalletId(), request.getTargetWalletId());

        // Lock BOTH wallets - always lock in consistent order to prevent deadlocks
        UUID firstId;
        UUID secondId;
        if (request.getSourceWalletId().compareTo(request.getTargetWalletId()) < 0) {
            firstId = request.getSourceWalletId();
            secondId = request.getTargetWalletId();
        } else {
            firstId = request.getTargetWalletId();
            secondId = request.getSourceWalletId();
        }

        Wallet first = findByExternalIdForUpdate(firstId);
        Wallet second = findByExternalIdForUpdate(secondId);

        // Assign source and target after locking
        Wallet source = first.getExternalId().equals(request.getSourceWalletId()) ? first : second;
        Wallet target = first.getExternalId().equals(request.getTargetWalletId()) ? first : second;

        validateWalletActive(source);
        validateWalletActive(target);

        // Same currency check
        validateCurrencyForTransfer(source.getCurrency(), target.getCurrency());

        BigDecimal amount = request.getAmount();

        // Check sufficient funds
        validateBalance(source, amount);

        // Update balances
        BigDecimal sourceNewBalance = source.getBalance().subtract(amount);
        BigDecimal targetNewBalance = target.getBalance().add(amount);

        source.setBalance(sourceNewBalance);
        target.setBalance(targetNewBalance);

        walletRepository.save(source);
        walletRepository.save(target);

        // Create paired ledger entries — same transactionId ties them together
        UUID transactionId = UUID.randomUUID();
        MoneyRequest moneyRequest = MoneyRequest.builder()
                .amount(request.getAmount())
                .description(request.getDescription())
                .build();

        createLedgerEntry(source, transactionId, EntryType.DEBIT, moneyRequest,
                sourceNewBalance, "TRANSFER_OUT", target.getExternalId().toString());

        createLedgerEntry(target, transactionId, EntryType.CREDIT, moneyRequest,
                targetNewBalance, "TRANSFER_IN", source.getExternalId().toString());

        log.info("Transferred {} {} from wallet {} to wallet {}",
                amount, source.getCurrency(),
                request.getSourceWalletId(), request.getTargetWalletId());

        return TransferResponse.builder()
                .transactionId(transactionId)
                .sourceWalletId(source.getExternalId())
                .targetWalletId(target.getExternalId())
                .amount(amount)
                .currency(source.getCurrency())
                .sourceBalanceAfter(sourceNewBalance)
                .targetBalanceAfter(targetNewBalance)
                .description(request.getDescription())
                .build();
    }

    // TRANSACTION HISTORY

    @Transactional(readOnly = true)
    public Page<LedgerEntryResponse> getTransactionHistory(UUID walletExternalId, Pageable pageable) {
        // Verify wallet exists
        findByExternalId(walletExternalId);

        return ledgerRepository
                .findByWalletIdOrderByCreatedAtDesc(walletExternalId, pageable)
                .map(this::mapToLedgerResponse);
    }

    private void validateWalletActive(Wallet wallet) {
        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new InvalidOperationException(
                    "Wallet " + wallet.getExternalId() + " is " + wallet.getStatus());
        }
    }

    private void createLedgerEntry(Wallet wallet, UUID transactionId, EntryType entryType,
                                   MoneyRequest request, BigDecimal balanceAfter,
                                   String referenceType, String referenceId) {
        LedgerEntry entry = LedgerEntry.builder()
                .transactionId(transactionId)
                .wallet(wallet)
                .entryType(entryType)
                .amount(request.getAmount())
                .balanceAfter(balanceAfter)
                .currency(wallet.getCurrency())
                .description(request.getDescription())
                .referenceType(referenceType)
                .referenceId(referenceId)
                .build();

        ledgerRepository.save(entry);
    }

    private void validateBalance(Wallet wallet, BigDecimal requestedAmount) {
        if (wallet.getBalance().compareTo(requestedAmount) < 0) {
            throw new InvalidOperationException(
                    "Insufficient funds. Available: " + wallet.getBalance()
                            + " " + wallet.getCurrency()
                            + ", Requested: " + requestedAmount);
        }
    }

    private void validateWalletsForTransfer(UUID sourceWalletId, UUID targetWalletId) {
        if (sourceWalletId.equals(targetWalletId)) {
            throw new InvalidOperationException("Cannot transfer to the same wallet");
        }
    }

    private void validateCurrencyForTransfer(String sourceCurrency, String targetCurrency) {
        if (!sourceCurrency.equals(targetCurrency)) {
            throw new InvalidOperationException(
                    "Cannot transfer between wallets with different currencies. " +
                            "Source: " + sourceCurrency + ", Target: " + targetCurrency);
        }
    }



    private Wallet findByExternalId(UUID externalId) {
        return walletRepository.findByExternalId(externalId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Wallet not found with id: " + externalId));
    }

    private Wallet findByExternalIdForUpdate(UUID externalId) {
        return walletRepository.findByExternalIdForUpdate(externalId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Wallet not found with id: " + externalId));
    }

    private WalletResponse mapToResponse(Wallet wallet) {
        return WalletResponse.builder()
                .id(wallet.getExternalId())
                .accountId(wallet.getAccount().getExternalId())
                .currency(wallet.getCurrency())
                .balance(wallet.getBalance())
                .status(wallet.getStatus())
                .createdAt(wallet.getCreatedAt())
                .updatedAt(wallet.getUpdatedAt())
                .build();
    }

    private LedgerEntryResponse mapToLedgerResponse(LedgerEntry entry) {
        return LedgerEntryResponse.builder()
                .id(entry.getExternalId())
                .transactionId(entry.getTransactionId())
                .walletId(entry.getWallet().getExternalId())
                .entryType(entry.getEntryType())
                .amount(entry.getAmount())
                .balanceAfter(entry.getBalanceAfter())
                .currency(entry.getCurrency())
                .description(entry.getDescription())
                .referenceType(entry.getReferenceType())
                .referenceId(entry.getReferenceId())
                .createdAt(entry.getCreatedAt())
                .build();
    }
}
