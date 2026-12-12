package com.devopshub.environment.dto;

import com.devopshub.environment.entity.EnvironmentStatus;
import com.devopshub.environment.entity.HealthCheck;

import java.time.Instant;

public record HealthCheckResponse(Long id, EnvironmentStatus status, Long responseMs, Integer httpStatus,
                                  String message, String source, Instant checkedAt) {

    public static HealthCheckResponse from(HealthCheck h) {
        return new HealthCheckResponse(h.getId(), h.getStatus(), h.getResponseMs(), h.getHttpStatus(),
                h.getMessage(), h.getSource(), h.getCheckedAt());
    }
}
