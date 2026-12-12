package com.devopshub.environment.probe;

import com.devopshub.environment.entity.EnvironmentStatus;

public record ProbeResult(EnvironmentStatus status, Long responseMs, Integer httpStatus, String message) {
}
