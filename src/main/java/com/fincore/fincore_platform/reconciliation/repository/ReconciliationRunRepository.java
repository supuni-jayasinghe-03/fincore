package com.fincore.fincore_platform.reconciliation.repository;

import com.fincore.fincore_platform.reconciliation.entity.ReconciliationRun;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReconciliationRunRepository extends JpaRepository<ReconciliationRun, Long> {

    Optional<ReconciliationRun> findByExternalId(UUID externalId);

    @Query("SELECT r FROM ReconciliationRun r ORDER BY r.startedAt DESC")
    Page<ReconciliationRun> findAllOrderByStartedAtDesc(Pageable pageable);
}
