package com.fincore.fincore_platform.provider.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ProviderPaymentResponse {

    private String providerId;
    private String referenceId;
    private String status;         // COMPLETED, FAILED, PROCESSING
    private BigDecimal amount;
    private String currency;
    private String paymentMethod;
    private String failureReason;
    private String message;
    private OffsetDateTime createdAt;
    private OffsetDateTime estimatedCompletion;

}
