package com.fincore.fincore_platform.reconciliation.repository;

import com.fincore.fincore_platform.reconciliation.entity.ReconciliationResult;
import com.fincore.fincore_platform.reconciliation.entity.ReconciliationResultStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReconciliationResultRepository extends JpaRepository<ReconciliationResult, Long> {

    List<ReconciliationResult> findByRunId(Long runId);

    List<ReconciliationResult> findByRunIdAndStatus(Long runId, ReconciliationResultStatus status);
}
