package com.fincore.fincore_platform.outbox.scheduler;

import com.fincore.fincore_platform.kafka.producer.EventPublisher;
import com.fincore.fincore_platform.outbox.entity.OutboxEvent;
import com.fincore.fincore_platform.outbox.entity.OutboxEventStatus;
import com.fincore.fincore_platform.outbox.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPoller {

    private final OutboxEventRepository eventRepository;
    private final EventPublisher eventPublisher;

    @Scheduled(fixedDelayString = "${fincore.outbox.poll-interval-ms:5000}")
    @Transactional
    public void pollAndPublish() {
        List<OutboxEvent> events = eventRepository.findEventsToProcess(OffsetDateTime.now(Clock.systemUTC()));

        if (CollectionUtils.isEmpty(events)) {
            return;
        }

        log.info("Outbox poller found {} events to process", events.size());

        // Group by aggregate to preserve per-aggregate ordering
        Map<String, List<OutboxEvent>> grouped = events.stream()
                .collect(Collectors.groupingBy(
                        e -> e.getAggregateType() + ":" + e.getAggregateId(),
                        LinkedHashMap::new,   // preserve insertion order
                        Collectors.toList()
                ));


        for (Map.Entry<String, List<OutboxEvent>> entry: grouped.entrySet()) {
            processAggregateGroup(entry.getKey(), entry.getValue());
        }
    }

    private void processAggregateGroup(String aggregateKey, List<OutboxEvent> events) {
        for (OutboxEvent event: events) {
            try {
                publishEvent(event);
                markAsProcessed(event);
            } catch (Exception e) {
                handleFailure(event, e);
                // Stop this aggregate group — later events for the same aggregate
                // must wait until this one succeeds to preserve ordering
                log.warn("Stopping aggregate group {} — event {} failed. " +
                                "Remaining {} events in group will retry next poll.",
                        aggregateKey, event.getId(), events.size() - events.indexOf(event) - 1);
                break;
            }
        }
    }

    private void publishEvent(OutboxEvent event) {
        String key = event.getAggregateId();

        if (event.getAggregateType().equals("Payment")) {
            eventPublisher.publishPaymentEvent(key, event.getPayload());
        } else {
            log.warn("Unknown aggregate type: {}", event.getAggregateType());
        }
    }

    private void markAsProcessed(OutboxEvent event) {
        event.setStatus(OutboxEventStatus.PROCESSED);
        event.setProcessedAt(OffsetDateTime.now(Clock.systemUTC()));
        eventRepository.save(event);
        log.info("Outbox event {} marked as PROCESSED", event.getId());
    }

    private void handleFailure(OutboxEvent event, Exception e) {
        event.setRetryCount(event.getRetryCount() + 1);

        if (event.getRetryCount() >= event.getMaxRetries()) {
            event.setStatus(OutboxEventStatus.DEAD);
            log.error("Outbox event {} exceeded max retries. Moving to DEAD. Error: {}",
                    event.getId(), e.getMessage());
        } else {
            event.setStatus(OutboxEventStatus.RETRY);
            // Exponential backoff: 5s, 25s, 125s, 625s, 3125s
            long delaySeconds = (long) Math.pow(5, event.getRetryCount());
            event.setNextRetryAt(
                    OffsetDateTime.now(Clock.systemUTC()).plusSeconds(delaySeconds));
            log.warn("Outbox event {} failed (attempt {}/{}). Retrying in {}s. Error: {}",
                    event.getId(), event.getRetryCount(), event.getMaxRetries(),
                    delaySeconds, e.getMessage());
        }

        eventRepository.save(event);
    }
}
