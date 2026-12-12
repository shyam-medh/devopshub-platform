package com.devopshub.deployment.dto;

import com.devopshub.deployment.entity.DeploymentEvent;
import com.devopshub.deployment.entity.DeploymentStatus;

import java.time.Instant;

public record DeploymentEventResponse(Long id, DeploymentStatus fromStatus, DeploymentStatus toStatus,
                                      String message, String actor, Instant createdAt) {

    public static DeploymentEventResponse from(DeploymentEvent e) {
        return new DeploymentEventResponse(e.getId(), e.getFromStatus(), e.getToStatus(), e.getMessage(), e.getActor(), e.getCreatedAt());
    }
}
