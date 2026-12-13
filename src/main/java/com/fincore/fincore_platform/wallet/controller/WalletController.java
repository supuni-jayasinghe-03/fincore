package com.fincore.fincore_platform.wallet.controller;

import com.fincore.fincore_platform.common.response.ApiResponse;
import com.fincore.fincore_platform.wallet.dto.*;
import com.fincore.fincore_platform.wallet.service.WalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import static com.fincore.fincore_platform.common.constant.RequestMappingConstant.WALLET_API;

@RestController
@RequestMapping(WALLET_API)
@RequiredArgsConstructor
@Tag(name = "Wallets", description = "Wallet management and money operations")
public class WalletController {

    private final WalletService walletService;

    @Operation(summary = "Create a wallet",
            description = "One wallet per currency per account. Account must be ACTIVE.")
    @PostMapping
    public ResponseEntity<ApiResponse<WalletResponse>> createWallet(
            @Valid @RequestBody WalletRequest request) {
        WalletResponse response = walletService.createWallet(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Wallet created successfully"));
    }

    @Operation(summary = "Get wallet by ID")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<WalletResponse>> getWallet(@PathVariable UUID id) {
        WalletResponse response = walletService.getWallet(id);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "List all wallets for an account")
    @GetMapping("/account/{accountId}")
    public ResponseEntity<ApiResponse<Page<WalletResponse>>> getWalletsByAccount(
            @PathVariable UUID accountId,
            @PageableDefault(size = 20) Pageable pageable) {
        Page<WalletResponse> response = walletService.getWalletsByAccount(accountId, pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "Deposit funds",
            description = "Credits the wallet. Creates a CREDIT ledger entry.")
    @PostMapping("/{id}/deposit")
    public ResponseEntity<ApiResponse<WalletResponse>> deposit(
            @PathVariable UUID id,
            @Valid @RequestBody MoneyRequest request) {
        WalletResponse response = walletService.deposit(id, request);
        return ResponseEntity.ok(ApiResponse.success(response, "Deposit successful"));
    }

    @Operation(summary = "Withdraw funds",
            description = "Debits the wallet. Fails if insufficient balance.")
    @PostMapping("/{id}/withdraw")
    public ResponseEntity<ApiResponse<WalletResponse>> withdraw(
            @PathVariable UUID id,
            @Valid @RequestBody MoneyRequest request) {
        WalletResponse response = walletService.withdraw(id, request);
        return ResponseEntity.ok(ApiResponse.success(response, "Withdrawal successful"));
    }

    @Operation(summary = "Transfer between wallets",
            description = "Same currency only. Creates paired DEBIT/CREDIT ledger entries with same transaction ID.")
    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<TransferResponse>> transfer(
            @Valid @RequestBody TransferRequest request) {
        TransferResponse response = walletService.transfer(request);
        return ResponseEntity.ok(ApiResponse.success(response, "Transfer successful"));
    }

    @Operation(summary = "Get transaction history",
            description = "Paginated ledger entries for a wallet, newest first")
    @GetMapping("/{id}/transactions")
    public ResponseEntity<ApiResponse<Page<LedgerEntryResponse>>> getTransactionHistory(
            @PathVariable UUID id,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        Page<LedgerEntryResponse> response = walletService.getTransactionHistory(id, pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
