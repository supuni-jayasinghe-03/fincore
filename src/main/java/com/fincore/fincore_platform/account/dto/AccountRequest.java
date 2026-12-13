package com.fincore.fincore_platform.account.dto;

import com.fincore.fincore_platform.account.entity.AccountType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountRequest {

    @NotNull(message = "Customer ID is required")
    private UUID customerId;      // This is the customer's externalId

    @NotNull(message = "Account type is required")
    private AccountType accountType;
}
