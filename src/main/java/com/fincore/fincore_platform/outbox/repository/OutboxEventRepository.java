package com.fincore.fincore_platform.outbox.repository;

import com.fincore.fincore_platform.outbox.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;

@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    @Query("SELECT e FROM OutboxEvent e WHERE e.status = 'PENDING' " +
            "OR (e.status = 'RETRY' AND e.nextRetryAt <= :now AND e.retryCount < e.maxRetries) " +
            "ORDER BY e.createdAt ASC")
    List<OutboxEvent> findEventsToProcess(@Param("now") OffsetDateTime now);

    List<OutboxEvent> findByAggregateTypeAndAggregateId(String aggregateType, String aggregateId);
}
