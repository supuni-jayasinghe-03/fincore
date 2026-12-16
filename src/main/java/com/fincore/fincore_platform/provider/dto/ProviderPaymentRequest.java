package com.fincore.fincore_platform.provider.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ProviderPaymentRequest {

    private String referenceId;
    private BigDecimal amount;
    private String currency;
    private String paymentMethod;
    private String description;
    private String idempotencyKey;

}
