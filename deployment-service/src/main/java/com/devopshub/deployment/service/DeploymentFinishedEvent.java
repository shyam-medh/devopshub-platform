package com.devopshub.deployment.service;

import com.devopshub.deployment.entity.DeploymentStatus;

/** Published (and handled after commit) whenever a deployment reaches a final status. */
public record DeploymentFinishedEvent(Long deploymentId, Long componentId, Long environmentId, String environmentType,
                                      String versionLabel, DeploymentStatus status, Long triggeredByUserId,
                                      String triggeredByUsername) {
}
