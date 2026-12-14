package com.fincore.fincore_platform.reconciliation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReconciliationScheduler {

    private final ReconciliationService reconciliationService;

    // Run every day at 2 AM UTC — low-traffic window
    @Scheduled(cron = "0 0 2 * * *")
    public void nightlyReconciliation() {
        log.info("Starting nightly scheduled reconciliation");
        reconciliationService.scheduledReconciliation();
        log.info("Completed nightly scheduled reconciliation");
    }
}
