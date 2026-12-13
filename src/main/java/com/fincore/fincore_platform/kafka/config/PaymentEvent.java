package com.fincore.fincore_platform.kafka.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentEvent {

    private String eventType;
    private String paymentId;
    private String idempotencyKey;
    private String paymentType;
    private BigDecimal amount;
    private String currency;
    private String status;
    private String sourceWalletId;
    private String targetWalletId;
    private String transactionId;
    private String failureReason;
    private OffsetDateTime timestamp;

}
