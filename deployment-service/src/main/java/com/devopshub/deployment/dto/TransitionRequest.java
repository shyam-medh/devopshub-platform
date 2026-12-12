package com.devopshub.deployment.dto;

import com.devopshub.deployment.entity.DeploymentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TransitionRequest(@NotNull DeploymentStatus to, @Size(max = 500) String message) {
}
