package com.fincore.fincore_platform.account.dto;

import com.fincore.fincore_platform.account.entity.AccountStatus;
import com.fincore.fincore_platform.account.entity.AccountType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountResponse {

    private UUID id;
    private UUID customerId;
    private String accountNumber;
    private AccountType accountType;
    private AccountStatus status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
