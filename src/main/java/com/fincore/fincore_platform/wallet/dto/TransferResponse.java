package com.fincore.fincore_platform.wallet.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TransferResponse {

    private UUID transactionId;
    private UUID sourceWalletId;
    private UUID targetWalletId;
    private BigDecimal amount;
    private String currency;
    private BigDecimal sourceBalanceAfter;
    private BigDecimal targetBalanceAfter;
    private String description;
}
