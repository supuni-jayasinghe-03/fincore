package com.fincore.fincore_platform.payment.dto;

import com.fincore.fincore_platform.payment.entity.PaymentStatus;
import com.fincore.fincore_platform.payment.entity.PaymentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentResponse {

    private UUID id;
    private String idempotencyKey;
    private UUID sourceWalletId;
    private UUID targetWalletId;
    private PaymentType paymentType;
    private BigDecimal amount;
    private String currency;
    private PaymentStatus status;
    private String failureReason;
    private String description;
    private UUID transactionId;
    private OffsetDateTime createdAt;
    private OffsetDateTime completedAt;
}
