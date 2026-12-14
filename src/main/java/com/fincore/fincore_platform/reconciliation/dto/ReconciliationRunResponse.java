package com.fincore.fincore_platform.reconciliation.dto;

import com.fincore.fincore_platform.reconciliation.entity.ReconciliationRunStatus;
import com.fincore.fincore_platform.reconciliation.entity.ReconciliationRunType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationRunResponse {

    private UUID id;
    private ReconciliationRunType runType;
    private ReconciliationRunStatus status;
    private int totalWallets;
    private int matchedCount;
    private int mismatchedCount;
    private int missingCount;
    private int unexpectedCount;
    private OffsetDateTime startedAt;
    private OffsetDateTime completedAt;
    private List<ReconciliationResultResponse> results;
}
