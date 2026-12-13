package com.fincore.fincore_platform.outbox.service;

import com.fincore.fincore_platform.outbox.entity.OutboxEvent;
import com.fincore.fincore_platform.outbox.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;

    /**
     * Save an event to the outbox — called WITHIN the same @Transactional
     * as the business operation. This guarantees atomicity.
     */
    public OutboxEvent saveEvent(String aggregateType, String aggregateId,
                                 String eventType, Map<String, Object> payload) {
        OutboxEvent event = OutboxEvent.builder()
                .aggregateType(aggregateType)
                .aggregateId(aggregateId)
                .eventType(eventType)
                .payload(payload)
                .build();

        OutboxEvent saved = outboxEventRepository.save(event);
        log.info("Outbox event saved: {} for {}: {}", eventType, aggregateType, aggregateId);
        return saved;
    }
}
