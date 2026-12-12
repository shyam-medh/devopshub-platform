package com.devopshub.environment.dto;

import com.devopshub.environment.entity.Environment;
import com.devopshub.environment.entity.EnvironmentStatus;
import com.devopshub.environment.entity.EnvironmentType;

import java.time.Instant;

public record EnvironmentResponse(Long id, Long componentId, EnvironmentType type, String serverUrl, String healthCheckPath,
                                  EnvironmentStatus status, Instant lastCheckedAt, Instant lastStatusChangeAt,
                                  Long lastResponseMs, Instant createdAt, Instant updatedAt, long version) {

    public static EnvironmentResponse from(Environment e) {
        return new EnvironmentResponse(e.getId(), e.getComponentId(), e.getType(), e.getServerUrl(), e.getHealthCheckPath(),
                e.getStatus(), e.getLastCheckedAt(), e.getLastStatusChangeAt(), e.getLastResponseMs(),
                e.getCreatedAt(), e.getUpdatedAt(), e.getVersion());
    }
}
