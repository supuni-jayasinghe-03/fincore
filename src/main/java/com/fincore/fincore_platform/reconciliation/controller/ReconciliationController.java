package com.fincore.fincore_platform.reconciliation.controller;

import com.fincore.fincore_platform.common.response.ApiResponse;
import com.fincore.fincore_platform.reconciliation.dto.ReconciliationRunResponse;
import com.fincore.fincore_platform.reconciliation.service.ReconciliationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import static com.fincore.fincore_platform.common.constant.RequestMappingConstant.RECONCILIATION_API;

@RestController
@RequestMapping(RECONCILIATION_API)
@RequiredArgsConstructor
@Tag(name = "Reconciliation", description = "Balance verification and audit trail")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;

    @Operation(summary = "Run full reconciliation",
            description = "Verifies all wallet balances against ledger entries. " +
                    "Returns MATCHED/MISMATCHED/MISSING/UNEXPECTED per wallet.")
    @PostMapping("/full")
    public ResponseEntity<ApiResponse<ReconciliationRunResponse>> reconcileAll() {
        ReconciliationRunResponse response = reconciliationService.reconcileAll();
        return ResponseEntity.ok(ApiResponse.success(response, "Full reconciliation completed"));
    }

    @Operation(summary = "Reconcile single wallet",
            description = "Verifies one wallet's balance against its ledger entries")
    @PostMapping("/wallet/{walletId}")
    public ResponseEntity<ApiResponse<ReconciliationRunResponse>> reconcileWallet(
            @PathVariable UUID walletId) {
        ReconciliationRunResponse response = reconciliationService.reconcileWallet(walletId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "Get reconciliation run details")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ReconciliationRunResponse>> getReconciliationRun(
            @PathVariable UUID id) {
        ReconciliationRunResponse response = reconciliationService.getReconciliationRun(id);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "Get reconciliation history",
            description = "Paginated list of past reconciliation runs, newest first")
    @GetMapping("/history")
    public ResponseEntity<ApiResponse<Page<ReconciliationRunResponse>>> getHistory(
            @PageableDefault(size = 20, sort = "startedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        Page<ReconciliationRunResponse> response =
                reconciliationService.getReconciliationHistory(pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
