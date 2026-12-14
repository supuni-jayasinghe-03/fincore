package com.fincore.fincore_platform.reconciliation.entity;

public enum ReconciliationResultStatus {
    MATCHED,             // Wallet balance == ledger sum
    MISMATCHED,          // Wallet balance != ledger sum
    MISSING_ENTRIES,     // Wallet has balance but no ledger entries
    UNEXPECTED_ENTRIES   // Ledger entries exist for deleted/unknown wallet
}
