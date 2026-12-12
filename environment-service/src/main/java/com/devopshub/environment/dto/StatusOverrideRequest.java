package com.devopshub.environment.dto;

import com.devopshub.environment.entity.EnvironmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Manual override. The next scheduled probe will replace it with the measured status. */
public record StatusOverrideRequest(@NotNull EnvironmentStatus status, @Size(max = 300) String reason) {
}
