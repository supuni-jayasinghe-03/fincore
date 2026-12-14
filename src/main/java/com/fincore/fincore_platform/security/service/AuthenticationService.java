package com.fincore.fincore_platform.security.service;

import com.fincore.fincore_platform.common.exception.DuplicateResourceException;
import com.fincore.fincore_platform.common.exception.InvalidOperationException;
import com.fincore.fincore_platform.security.dto.AuthResponse;
import com.fincore.fincore_platform.security.dto.LoginRequest;
import com.fincore.fincore_platform.security.dto.RefreshTokenRequest;
import com.fincore.fincore_platform.security.dto.RegisterRequest;
import com.fincore.fincore_platform.security.entity.AppUser;
import com.fincore.fincore_platform.security.entity.RefreshToken;
import com.fincore.fincore_platform.security.entity.UserRole;
import com.fincore.fincore_platform.security.repository.RefreshTokenRepository;
import com.fincore.fincore_platform.security.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCK_DURATION_MINUTES = 15;

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;

    // REGISTER
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("Email already registered: " + request.getEmail());
        }

        AppUser user = AppUser.builder()
                .email(request.getEmail().toLowerCase().trim())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .role(UserRole.USER)
                .build();

        user = userRepository.save(user);
        log.info("New user registered: {}", user.getEmail());

        return generateAuthResponse(user);
    }

    // LOGIN
    @Transactional(noRollbackFor = {BadCredentialsException.class, LockedException.class})
    public AuthResponse login(LoginRequest request) {
        AppUser user = userRepository.findByEmail(request.getEmail().toLowerCase().trim())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        // Check if account is locked
        if (user.isAccountLocked()) {
            throw new LockedException(
                    "Account is locked until " + user.getLockedUntil()
                            + ". Too many failed login attempts.");
        }

        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(
                    request.getEmail(), request.getPassword()));
        } catch (BadCredentialsException e) {
            handleFailedLogin(user);
            throw new BadCredentialsException("Invalid email or password");
        } catch (LockedException e) {
            // Account was locked by Spring's own check — just re-throw with our message
            throw new LockedException(
                    "Account is locked until " + user.getLockedUntil()
                            + ". Too many failed login attempts.");
        }

        // Successful login — reset failed attempts
        user.setFailedAttempts(0);
        user.setLocked(false);
        user.setLockedUntil(null);
        user.setLastLoginAt(OffsetDateTime.now(Clock.systemUTC()));
        userRepository.save(user);

        log.info("User logged in: {}", user.getEmail());

        return generateAuthResponse(user);
    }

    // REFRESH TOKEN
    @Transactional
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(request.getRefreshToken())
                .orElseThrow(() -> new InvalidOperationException("Invalid refresh token"));

        if (!refreshToken.isUsable()) {
            // Potential token reuse attack — revoke ALL tokens for this user
            refreshTokenRepository.revokeAllByUserId(refreshToken.getUser().getId());
            log.error("SECURITY ALERT: Refresh token reuse detected for user {}",
                    refreshToken.getUser().getEmail());
            throw new InvalidOperationException(
                    "Refresh token expired or revoked. Please login again.");
        }

        // Revoke the old refresh token (rotation)
        refreshToken.setRevoked(true);
        refreshTokenRepository.save(refreshToken);

        AppUser user = refreshToken.getUser();
        return generateAuthResponse(user);
    }

    // LOGOUT
    @Transactional
    public void logout(String refreshToken) {
        refreshTokenRepository.findByToken(refreshToken)
                .ifPresent(token -> {
                    token.setRevoked(true);
                    refreshTokenRepository.save(token);
                    log.info("User logged out: {}", token.getUser().getEmail());
                });
    }

    @Transactional
    public void logoutAll(Long userId) {
        refreshTokenRepository.revokeAllByUserId(userId);
        log.info("All sessions revoked for the user ID: {}", userId);
    }

    private AuthResponse generateAuthResponse(AppUser user) {
        User userDetails = new User(
                user.getEmail(),
                user.getPasswordHash(),
                List.of(new org.springframework.security.core.authority
                        .SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
        );

        Map<String, Object> claims = Map.of(
                "role", user.getRole().name(),
                "userId", user.getExternalId().toString()
        );

        String accessToken = jwtService.generateAccessToken(userDetails, claims);
        String refreshTokenStr = jwtService.generateRefreshToken(userDetails);

        // Save refresh token
        RefreshToken refreshToken = RefreshToken.builder()
                .token(refreshTokenStr)
                .user(user)
                .expiresAt(OffsetDateTime.now(Clock.systemUTC())
                        .plusSeconds(jwtService.getRefreshTokenExpirationMs() / 1000))
                .build();
        refreshTokenRepository.save(refreshToken);

        return AuthResponse.builder()
                .userId(user.getExternalId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole())
                .accessToken(accessToken)
                .refreshToken(refreshTokenStr)
                .expiresIn(jwtService.getAccessTokenExpirationMs() / 1000)
                .build();
    }

    private void handleFailedLogin(AppUser user) {
        int attempts = user.getFailedAttempts() + 1;
        user.setFailedAttempts(attempts);

        if (attempts >= MAX_FAILED_ATTEMPTS) {
            user.setLocked(true);
            user.setLockedUntil(OffsetDateTime.now(Clock.systemUTC()).plusMinutes(LOCK_DURATION_MINUTES));
            log.warn("Account locked for user {} after {} failed attempts",
                    user.getEmail(), attempts);
        }

        userRepository.save(user);
    }
}
