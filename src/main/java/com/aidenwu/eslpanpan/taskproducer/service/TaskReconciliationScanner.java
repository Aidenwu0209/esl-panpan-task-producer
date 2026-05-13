package com.aidenwu.eslpanpan.taskproducer.service;

import com.aidenwu.eslpanpan.taskproducer.config.TaskReconciliationProperties;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.task-reconciliation", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TaskReconciliationScanner {

    private final CommandTaskService commandTaskService;
    private final TaskReconciliationProperties properties;

    @Scheduled(fixedDelayString = "${app.task-reconciliation.scan-interval:60000}")
    public void reconcileStaleActiveTasks() {
        Instant cutoff = Instant.now().minus(properties.getStaleAfter());
        int reconciled = commandTaskService.markStaleTasksTimedOut(cutoff, properties.getBatchSize());
        if (reconciled > 0) {
            log.warn("Marked {} stale active producer task(s) as TIMEOUT", reconciled);
        }
    }
}
