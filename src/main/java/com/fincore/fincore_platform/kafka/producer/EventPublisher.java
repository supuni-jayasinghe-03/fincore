package com.fincore.fincore_platform.kafka.producer;

import com.fincore.fincore_platform.kafka.config.KafkaTopicConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Component
@RequiredArgsConstructor
public class EventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public CompletableFuture<SendResult<String, String>> publishPaymentEvent(
            String key, Map<String, Object> payload) {

        String topic = KafkaTopicConfig.PAYMENT_EVENTS;
        String json = serialize(payload);

        CompletableFuture<SendResult<String, String>> future = kafkaTemplate.send(topic, key, json);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish to {}: key={}, error={}",
                        topic, key, ex.getMessage());
            } else {
                log.info("Published to {}: key={}, partition={}, offset={}",
                        topic, key,
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            }
        });
        return future;
    }
    public void publishToDlq(String key, Object payload, String errorReason) {
        String topic = KafkaTopicConfig.PAYMENT_DLQ;

        Map<String, Object> dlqMessage = Map.of(
                "originalPayload", payload,
                "errorReason", errorReason,
                "timestamp", System.currentTimeMillis()
        );

        kafkaTemplate.send(topic, key, serialize(dlqMessage));
        log.warn("Message sent to DLQ: key={}, reason={}", key, errorReason);
    }

    private String serialize(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JacksonException e) {
            throw new RuntimeException("Failed to serialize event payload", e);
        }
    }
}
