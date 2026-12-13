package com.fincore.fincore_platform.customer.dto;

import com.fincore.fincore_platform.customer.entity.CustomerStatus;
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
public class CustomerResponse {

    private UUID id;           // This is externalId — API never exposes internal DB id
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private CustomerStatus status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
