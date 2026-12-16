package com.fincore.fincore_platform.provider.controller;

import com.fincore.fincore_platform.common.metrics.PaymentMetrics;
import com.fincore.fincore_platform.provider.dto.WebhookPayload;
import com.fincore.fincore_platform.provider.service.ProviderPaymentService;
import com.fincore.fincore_platform.provider.service.WebhookVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static com.fincore.fincore_platform.common.constant.RequestMappingConstant.WEBHOOK_API;

@Slf4j
@RestController
@RequestMapping(WEBHOOK_API)
@RequiredArgsConstructor
@Tag(name = "Webhooks", description = "Payment provider webhook callbacks")
public class WebhookController {

    private final WebhookVerificationService verificationService;
    private final ProviderPaymentService paymentService;
    private final PaymentMetrics paymentMetrics;

    @Operation(summary = "Receive payment webhook from provider",
            description = "Verifies HMAC signature and processes payment status updates")
    @PostMapping("/payment")
    public ResponseEntity<Map<String, String>> handlePaymentWebhook(
            @RequestHeader(value = "X-Webhook-Signature", required = false) String signature,
            @RequestBody String rawPayload) {
        log.info("Webhook received");
        paymentMetrics.incrementWebhooksReceived();

        // 1. Verification Signature
        if (!verificationService.verifySignature(rawPayload, signature)) {
            log.error("SECURITY: Webhook signature verification failed");
            paymentMetrics.incrementWebhooksInvalid();
            return ResponseEntity.status(401)
                    .body(Map.of("Error", "Invalid signature"));
        }

        // 2. Parse Payload
        WebhookPayload payload;
        try {
            ObjectMapper mapper = new ObjectMapper();
            payload = mapper.readValue(rawPayload, WebhookPayload.class);
        } catch (Exception e) {
            log.error("Failed to parse webhook payload: {}", e.getMessage());
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Invalid payload"));
        }

        // 3. Process the event
        Map<String, Object> data = payload.getData();
        String referenceId = (String) data.get("reference_id");
        String failureReason = (String) data.get("failure_reason");

        paymentService.handleWebhookEvent(
                payload.getEventType(), referenceId, failureReason);

        // Always return 200 — even if processing fails internally
        return ResponseEntity.ok(Map.of("Status", "Received"));
    }
}
