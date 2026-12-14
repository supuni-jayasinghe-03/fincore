package com.fincore.fincore_platform.security.entity;

public enum UserRole {
    ADMIN,      // Full access — manage users, run reconciliation, view all data
    USER,       // Standard access — manage own accounts, wallets, payments
    VIEWER      // Read-only access — view accounts, wallets, reports
}
