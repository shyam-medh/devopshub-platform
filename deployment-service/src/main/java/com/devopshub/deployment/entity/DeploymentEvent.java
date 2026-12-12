package com.devopshub.deployment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Append-only audit trail entry; doubles as the deployment's "log". */
@Entity
@Table(name = "deployment_events")
public class DeploymentEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deployment_id", nullable = false)
    private Long deploymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 20)
    private DeploymentStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 20)
    private DeploymentStatus toStatus;

    @Column(length = 500)
    private String message;

    @Column(nullable = false, length = 50)
    private String actor;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected DeploymentEvent() {
    }

    public DeploymentEvent(Long deploymentId, DeploymentStatus fromStatus, DeploymentStatus toStatus,
                           String message, String actor, Instant createdAt) {
        this.deploymentId = deploymentId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.message = message != null && message.length() > 500 ? message.substring(0, 500) : message;
        this.actor = actor;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getDeploymentId() { return deploymentId; }
    public DeploymentStatus getFromStatus() { return fromStatus; }
    public DeploymentStatus getToStatus() { return toStatus; }
    public String getMessage() { return message; }
    public String getActor() { return actor; }
    public Instant getCreatedAt() { return createdAt; }
}
