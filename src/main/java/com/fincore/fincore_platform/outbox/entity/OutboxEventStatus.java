package com.fincore.fincore_platform.outbox.entity;

public enum OutboxEventStatus {
    PENDING,
    PROCESSING,
    PROCESSED,
    RETRY,
    DEAD
}
