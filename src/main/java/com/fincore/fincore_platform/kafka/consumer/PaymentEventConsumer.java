package com.fincore.fincore_platform.kafka.consumer;

import com.fincore.fincore_platform.kafka.config.KafkaTopicConfig;
import com.fincore.fincore_platform.kafka.producer.EventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventConsumer {

    private final EventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    @KafkaListener(
            topics = KafkaTopicConfig.PAYMENT_EVENTS,
            groupId = "fincore-notification-service",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void handlePaymentEvent(ConsumerRecord<String, String> consumerRecord,
                                   Acknowledgment acknowledgment) {

        String key = consumerRecord.key();

        log.info("Received payment event: key={}, partition={}, offset={}",
                key,
                consumerRecord.partition(),
                consumerRecord.offset());

        try {
            Map<String, Object> payload = objectMapper.readValue(
                    consumerRecord.value(), new TypeReference<>() {});

            String eventType = (String) payload.get("eventType");
            switch (eventType) {
                case "PAYMENT_COMPLETED" -> handlePaymentCompleted(payload);
                case "PAYMENT_FAILED" -> handlePaymentFailed(payload);
                default -> log.warn("Unknown event type: {}", eventType);
            }

            // Acknowledge after successful processing
            acknowledgment.acknowledge();
            log.info("Acknowledged payment event: key={}", key);
        } catch (Exception e) {
            log.error("Failed to process payment event: key={}, error={}",
                    key, e.getMessage(), e);
            // Send to DLQ instead of blocking the partition
            eventPublisher.publishToDlq(key, consumerRecord.value(), e.getMessage());
            // Still acknowledge — the message is now in the DLQ
            acknowledgment.acknowledge();
        }
    }

    private void handlePaymentCompleted(Map<String, Object> payload) {
        String paymentId = (String) payload.get("paymentId");
        String amount = (String) payload.get("amount");
        String currency = (String) payload.get("currency");
        String paymentType = (String) payload.get("paymentType");

        // In a real system, this would:
        // - Send push notification to the customer
        // - Update a read model / projection
        // - Trigger downstream services (rewards, analytics)
        log.info("Payment completed notification: {} {} {} ({})",
                paymentType, amount, currency, paymentId);
    }

    private void handlePaymentFailed(Map<String, Object> payload) {
        String paymentId = (String) payload.get("paymentId");
        String reason = (String) payload.get("failureReason");

        // In a real system, this would:
        // - Send failure notification to the customer
        // - Alert the ops team if it's a system error
        // - Update dashboards
        log.warn("Payment failed notification: {} reason: {}", paymentId, reason);
    }
}
