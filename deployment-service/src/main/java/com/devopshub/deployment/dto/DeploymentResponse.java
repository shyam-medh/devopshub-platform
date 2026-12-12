package com.devopshub.deployment.dto;

import com.devopshub.deployment.entity.Deployment;
import com.devopshub.deployment.entity.DeploymentStatus;

import java.time.Instant;
import java.util.Set;

public record DeploymentResponse(
        Long id, Long componentId, Long environmentId, String environmentType,
        String versionLabel, String commitHash, String branch, DeploymentStatus status,
        Set<DeploymentStatus> allowedTransitions,
        Long triggeredByUserId, String triggeredByUsername, Long rollbackOfDeploymentId, String notes,
        Instant startedAt, Instant completedAt, Instant createdAt, long version) {

    public static DeploymentResponse from(Deployment d) {
        return new DeploymentResponse(d.getId(), d.getComponentId(), d.getEnvironmentId(), d.getEnvironmentType(),
                d.getVersionLabel(), d.getCommitHash(), d.getBranch(), d.getStatus(), d.getStatus().allowedNext(),
                d.getTriggeredByUserId(), d.getTriggeredByUsername(), d.getRollbackOfDeploymentId(), d.getNotes(),
                d.getStartedAt(), d.getCompletedAt(), d.getCreatedAt(), d.getVersion());
    }
}
