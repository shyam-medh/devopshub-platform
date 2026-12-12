package com.devopshub.environment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "devopshub.health")
public record HealthProperties(boolean enabled, long intervalMs, long timeoutMs, long degradedAfterMs,
                               int parallelism, int retentionDays) {

    public HealthProperties {
        intervalMs = intervalMs > 0 ? intervalMs : 60_000;
        timeoutMs = timeoutMs > 0 ? timeoutMs : 3_000;
        degradedAfterMs = degradedAfterMs > 0 ? degradedAfterMs : 1_500;
        parallelism = parallelism > 0 ? parallelism : 8;
        retentionDays = retentionDays > 0 ? retentionDays : 30;
    }
}
