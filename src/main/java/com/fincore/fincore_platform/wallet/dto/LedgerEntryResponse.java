package com.fincore.fincore_platform.wallet.dto;

import com.fincore.fincore_platform.ledger.entity.EntryType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LedgerEntryResponse {

    private UUID id;
    private UUID transactionId;
    private UUID walletId;
    private EntryType entryType;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private String currency;
    private String description;
    private String referenceType;
    private String referenceId;
    private OffsetDateTime createdAt;
}
