package com.fincore.fincore_platform.security.dto;

import com.fincore.fincore_platform.security.entity.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

    private UUID userId;
    private String email;
    private String firstName;
    private String lastName;
    private UserRole role;
    private String accessToken;
    private String refreshToken;
    private long expiresIn;  // seconds until access token expires
}
