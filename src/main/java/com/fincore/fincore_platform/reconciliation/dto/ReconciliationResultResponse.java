package com.fincore.fincore_platform.reconciliation.dto;

import com.fincore.fincore_platform.reconciliation.entity.ReconciliationResultStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationResultResponse {

    private UUID walletId;
    private String currency;
    private BigDecimal walletBalance;
    private BigDecimal ledgerBalance;
    private BigDecimal difference;
    private ReconciliationResultStatus status;
    private String details;
}
