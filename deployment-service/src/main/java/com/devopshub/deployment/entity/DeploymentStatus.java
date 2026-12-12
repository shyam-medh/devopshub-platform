package com.devopshub.deployment.entity;

import java.util.EnumSet;
import java.util.Set;

/**
 * Deployment lifecycle. The only legal moves:
 * <pre>
 * PENDING ──► IN_PROGRESS ──► SUCCEEDED ──► ROLLED_BACK
 *    │             ├────────► FAILED
 *    └────────────►└────────► CANCELLED
 * </pre>
 * FAILED, CANCELLED and ROLLED_BACK are terminal.
 */
public enum DeploymentStatus {
    PENDING,
    IN_PROGRESS,
    SUCCEEDED,
    FAILED,
    CANCELLED,
    ROLLED_BACK;

    public Set<DeploymentStatus> allowedNext() {
        return switch (this) {
            case PENDING -> EnumSet.of(IN_PROGRESS, CANCELLED);
            case IN_PROGRESS -> EnumSet.of(SUCCEEDED, FAILED, CANCELLED);
            case SUCCEEDED -> EnumSet.of(ROLLED_BACK);
            case FAILED, CANCELLED, ROLLED_BACK -> EnumSet.noneOf(DeploymentStatus.class);
        };
    }

    public boolean canTransitionTo(DeploymentStatus target) {
        return allowedNext().contains(target);
    }

    /** True while the deployment still occupies its environment. */
    public boolean isActive() {
        return this == PENDING || this == IN_PROGRESS;
    }

    /** True when the run has reached its end (success included, even though it may later be rolled back). */
    public boolean isFinished() {
        return !isActive();
    }
}
