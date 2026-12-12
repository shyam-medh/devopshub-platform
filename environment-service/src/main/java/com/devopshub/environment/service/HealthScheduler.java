package com.devopshub.environment.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "devopshub.health.enabled", havingValue = "true", matchIfMissing = true)
public class HealthScheduler {

    private static final Logger log = LoggerFactory.getLogger(HealthScheduler.class);

    private final HealthCheckService healthChecks;

    public HealthScheduler(HealthCheckService healthChecks) {
        this.healthChecks = healthChecks;
    }

    @Scheduled(initialDelayString = "${devopshub.health.interval-ms:60000}", fixedDelayString = "${devopshub.health.interval-ms:60000}")
    public void sweep() {
        int count = healthChecks.checkAll();
        log.debug("Health sweep finished for {} environments", count);
    }

    @Scheduled(cron = "0 30 3 * * *")
    public void purge() {
        log.info("Purged {} old health records", healthChecks.purgeOldHistory());
    }
}
