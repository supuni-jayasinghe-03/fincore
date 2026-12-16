package com.fincore.fincore_platform.provider.client;

import com.fincore.fincore_platform.provider.service.WebhookVerificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookVerificationServiceTest {

    private WebhookVerificationService verificationService;
    private static final String SECRET = "test-webhook-secret";

    @BeforeEach
    void setup() {
        verificationService = new WebhookVerificationService();
        ReflectionTestUtils.setField(verificationService, "webhookSecret", SECRET);
    }

    @Test
    @DisplayName("should verify valid HMAC signature")
    void shouldVerifyValidSignature() throws Exception {
        String payload = "{\"event_type\":\"payment.completed\",\"data\":{}}";
        String signature = "sha256=" + computeHmac(payload);

        assertThat(verificationService.verifySignature(payload, signature)).isTrue();
    }

    @Test
    @DisplayName("should reject invalid signature")
    void shouldRejectInvalidSignature() {
        String payload = "{\"event_type\":\"payment.completed\"}";
        String wrongSignature = "sha256=invalidhash123";

        assertThat(verificationService.verifySignature(payload, wrongSignature)).isFalse();
    }

    @Test
    @DisplayName("should reject missing signature header")
    void shouldRejectMissingSignature() {
        assertThat(verificationService.verifySignature("{}", null)).isFalse();
    }

    @Test
    @DisplayName("should reject tampered payload")
    void shouldRejectTamperedPayload() throws Exception {
        String originalPayload = "{\"amount\":\"100.00\"}";
        String signature = "sha256=" + computeHmac(originalPayload);

        // Attacker changes amount
        String tamperedPayload = "{\"amount\":\"10000.00\"}";

        assertThat(verificationService.verifySignature(tamperedPayload, signature)).isFalse();
    }

    private String computeHmac(String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(WebhookVerificationServiceTest.SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
