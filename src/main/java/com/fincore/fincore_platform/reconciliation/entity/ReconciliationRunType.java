package com.fincore.fincore_platform.reconciliation.entity;

public enum ReconciliationRunType {
    FULL, //All wallets
    WALLET, // Single wallets
    SCHEDULED //Automated nightly run
}
