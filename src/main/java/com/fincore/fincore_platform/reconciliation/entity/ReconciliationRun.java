package com.fincore.fincore_platform.reconciliation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReconciliationRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_id", nullable = false, unique = true, updatable = false)
    private UUID externalId;

    @Enumerated(EnumType.STRING)
    @Column(name = "run_type", nullable = false, length = 30)
    private ReconciliationRunType runType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReconciliationRunStatus status;

    @Column(name = "total_wallets", nullable = false)
    @Builder.Default
    private int totalWallets = 0;

    @Column(name = "matched_count", nullable = false)
    @Builder.Default
    private int matchedCount = 0;

    @Column(name = "mismatched_count", nullable = false)
    @Builder.Default
    private int mismatchedCount = 0;

    @Column(name = "missing_count", nullable = false)
    @Builder.Default
    private int missingCount = 0;

    @Column(name = "unexpected_count", nullable = false)
    @Builder.Default
    private int unexpectedCount = 0;

    @Column(name = "started_at", nullable = false, updatable = false)
    private OffsetDateTime startedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @OneToMany(mappedBy = "run", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ReconciliationResult> results = new ArrayList<>();

    @PrePersist
    public void prePersist() {
        if (externalId == null) externalId = UUID.randomUUID();
        if (status == null) status = ReconciliationRunStatus.RUNNING;
        if (startedAt == null) startedAt = OffsetDateTime.now(java.time.Clock.systemUTC());
    }
}
