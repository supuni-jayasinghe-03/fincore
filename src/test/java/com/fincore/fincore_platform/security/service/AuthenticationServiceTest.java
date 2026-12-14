package com.fincore.fincore_platform.security.service;

import com.fincore.fincore_platform.common.exception.DuplicateResourceException;
import com.fincore.fincore_platform.security.dto.AuthResponse;
import com.fincore.fincore_platform.security.dto.LoginRequest;
import com.fincore.fincore_platform.security.dto.RegisterRequest;
import com.fincore.fincore_platform.security.entity.AppUser;
import com.fincore.fincore_platform.security.entity.RefreshToken;
import com.fincore.fincore_platform.security.entity.UserRole;
import com.fincore.fincore_platform.security.repository.RefreshTokenRepository;
import com.fincore.fincore_platform.security.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private JwtService jwtService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthenticationService authenticationService;

    @Test
    @DisplayName("should register new user successfully")
    void shouldRegisterNewUser() {
        RegisterRequest request = RegisterRequest.builder()
                .email("test@example.com")
                .password("SecurePass123!")
                .firstName("John")
                .lastName("Doe")
                .build();

        when(userRepository.existsByEmail("test@example.com")).thenReturn(false);
        when(passwordEncoder.encode("SecurePass123!")).thenReturn("$2a$12$hashed");
        when(userRepository.save(any(AppUser.class))).thenAnswer(inv -> {
            AppUser u = inv.getArgument(0);
            u.setId(1L);
            u.setExternalId(UUID.randomUUID());
            return u;
        });
        when(jwtService.generateAccessToken(any(), any())).thenReturn("access-token");
        when(jwtService.generateRefreshToken(any())).thenReturn("refresh-token");
        when(jwtService.getAccessTokenExpirationMs()).thenReturn(900000L);
        when(jwtService.getRefreshTokenExpirationMs()).thenReturn(604800000L);
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = authenticationService.register(request);

        assertThat(response.getEmail()).isEqualTo("test@example.com");
        assertThat(response.getRole()).isEqualTo(UserRole.USER);
        assertThat(response.getAccessToken()).isEqualTo("access-token");
        assertThat(response.getRefreshToken()).isEqualTo("refresh-token");
        verify(userRepository).save(any(AppUser.class));
    }

    @Test
    @DisplayName("should reject duplicate email registration")
    void shouldRejectDuplicateEmail() {
        RegisterRequest request = RegisterRequest.builder()
                .email("existing@example.com")
                .password("SecurePass123!")
                .firstName("Jane")
                .lastName("Doe")
                .build();

        when(userRepository.existsByEmail("existing@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authenticationService.register(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("Email already registered");
    }

    @Test
    @DisplayName("should lock account after 5 failed login attempts")
    void shouldLockAccountAfterMaxAttempts() {
        AppUser user = AppUser.builder()
                .id(1L).externalId(UUID.randomUUID())
                .email("test@example.com")
                .passwordHash("$2a$12$hashed")
                .firstName("John").lastName("Doe")
                .role(UserRole.USER)
                .failedAttempts(4)  // One more attempt will trigger lock
                .locked(false)
                .enabled(true)
                .build();

        LoginRequest request = LoginRequest.builder()
                .email("test@example.com")
                .password("WrongPassword")
                .build();

        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authenticationService.login(request))
                .isInstanceOf(BadCredentialsException.class);

        assertThat(user.isLocked()).isTrue();
        assertThat(user.getFailedAttempts()).isEqualTo(5);
        assertThat(user.getLockedUntil()).isNotNull();
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("should reject login for locked account")
    void shouldRejectLockedAccount() {
        AppUser user = AppUser.builder()
                .id(1L).externalId(UUID.randomUUID())
                .email("locked@example.com")
                .passwordHash("$2a$12$hashed")
                .firstName("John").lastName("Doe")
                .role(UserRole.USER)
                .failedAttempts(5)
                .locked(true)
                .lockedUntil(OffsetDateTime.now().plusMinutes(10))
                .enabled(true)
                .build();

        LoginRequest request = LoginRequest.builder()
                .email("locked@example.com")
                .password("AnyPassword")
                .build();

        when(userRepository.findByEmail("locked@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authenticationService.login(request))
                .isInstanceOf(org.springframework.security.authentication.LockedException.class)
                .hasMessageContaining("Account is locked");
    }
}
