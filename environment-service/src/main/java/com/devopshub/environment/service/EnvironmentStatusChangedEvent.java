package com.devopshub.environment.service;

import com.devopshub.environment.entity.EnvironmentStatus;
import com.devopshub.environment.entity.EnvironmentType;

/** Published when an environment's status actually changes (will be forwarded to Kafka via an outbox). */
public record EnvironmentStatusChangedEvent(Long environmentId, Long componentId, EnvironmentType type,
                                            EnvironmentStatus from, EnvironmentStatus to) {
}
