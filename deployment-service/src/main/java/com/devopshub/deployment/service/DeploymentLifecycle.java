package com.devopshub.deployment.service;

import com.devopshub.common.error.DevOpsHubException;
import com.devopshub.deployment.entity.Deployment;
import com.devopshub.deployment.entity.DeploymentEvent;
import com.devopshub.deployment.entity.DeploymentStatus;
import com.devopshub.deployment.repository.DeploymentEventRepository;
import com.devopshub.deployment.repository.DeploymentRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * The only place that changes a deployment's status. Every change is validated against the state machine,
 * timestamped, appended to the audit trail and committed atomically.
 */
@Service
public class DeploymentLifecycle {

    private final DeploymentRepository deployments;
    private final DeploymentEventRepository events;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    public DeploymentLifecycle(DeploymentRepository deployments, DeploymentEventRepository events,
                               ApplicationEventPublisher publisher, Clock clock) {
        this.deployments = deployments;
        this.events = events;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** Persists a new PENDING deployment together with its first audit entry. */
    @Transactional
    public Deployment create(Deployment deployment, String actor, String message) {
        Deployment saved = deployments.saveAndFlush(deployment);
        events.save(new DeploymentEvent(saved.getId(), null, DeploymentStatus.PENDING, message, actor, Instant.now(clock)));
        return saved;
    }

    @Transactional
    public Deployment transition(Long id, DeploymentStatus to, String message, String actor) {
        Deployment d = deployments.findById(id)
                .orElseThrow(() -> DevOpsHubException.notFound("Deployment not found with id " + id));
        DeploymentStatus from = d.getStatus();
        if (!from.canTransitionTo(to)) {
            throw DevOpsHubException.unprocessable("INVALID_TRANSITION",
                    "Cannot move deployment from " + from + " to " + to + ". Allowed: " + from.allowedNext());
        }
        Instant now = Instant.now(clock);
        d.setStatus(to);
        if (to == DeploymentStatus.IN_PROGRESS) {
            d.setStartedAt(now);
        }
        if (to.isFinished() && d.getCompletedAt() == null) {
            d.setCompletedAt(now);
        }
        deployments.save(d);
        events.save(new DeploymentEvent(id, from, to, message, actor, now));
        if (to.isFinished()) {
            publisher.publishEvent(new DeploymentFinishedEvent(id, d.getComponentId(), d.getEnvironmentId(),
                d.getEnvironmentType(), d.getVersionLabel(), to, d.getTriggeredByUserId(), d.getTriggeredByUsername()));
        }
        return d;
    }

    /** Appends a log line without changing the status. */
    @Transactional
    public void log(Long id, String message, String actor) {
        deployments.findById(id).ifPresent(d ->
                events.save(new DeploymentEvent(id, d.getStatus(), d.getStatus(), message, actor, Instant.now(clock))));
    }

    /** Marks {@code target} ROLLED_BACK and queues a new deployment of {@code previous}'s version, atomically. */
    @Transactional
    public Deployment rollback(Long targetId, Deployment replacement, String actor) {
        transition(targetId, DeploymentStatus.ROLLED_BACK, "Rolled back by " + actor, actor);
        Deployment saved = deployments.saveAndFlush(replacement);
        events.save(new DeploymentEvent(saved.getId(), null, DeploymentStatus.PENDING,
                "Rollback of deployment #" + targetId + " to version " + replacement.getVersionLabel(), actor, Instant.now(clock)));
        return saved;
    }

    @Transactional(readOnly = true)
    public DeploymentStatus statusOf(Long id) {
        return deployments.findById(id).map(Deployment::getStatus).orElse(null);
    }
}
