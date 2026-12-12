package com.devopshub.deployment.entity;

import com.devopshub.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "deployments")
public class Deployment extends BaseEntity {

    @Column(name = "component_id", nullable = false)
    private Long componentId;

    @Column(name = "environment_id", nullable = false)
    private Long environmentId;

    /** DEV / STAGING / PRODUCTION, copied at trigger time so history stays meaningful. */
    @Column(name = "environment_type", nullable = false, length = 20)
    private String environmentType;

    @Column(name = "version_label", nullable = false, length = 100)
    private String versionLabel;

    @Column(name = "commit_hash", length = 40)
    private String commitHash;

    @Column(nullable = false, length = 100)
    private String branch;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DeploymentStatus status = DeploymentStatus.PENDING;

    @Column(name = "triggered_by_user_id", nullable = false)
    private Long triggeredByUserId;

    @Column(name = "triggered_by_username", nullable = false, length = 50)
    private String triggeredByUsername;

    @Column(name = "rollback_of_deployment_id")
    private Long rollbackOfDeploymentId;

    @Column(length = 500)
    private String notes;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected Deployment() {
    }

    public Deployment(Long componentId, Long environmentId, String environmentType, String versionLabel,
                      String commitHash, String branch, Long triggeredByUserId, String triggeredByUsername,
                      String notes, Long rollbackOfDeploymentId) {
        this.componentId = componentId;
        this.environmentId = environmentId;
        this.environmentType = environmentType;
        this.versionLabel = versionLabel;
        this.commitHash = commitHash;
        this.branch = branch;
        this.triggeredByUserId = triggeredByUserId;
        this.triggeredByUsername = triggeredByUsername;
        this.notes = notes;
        this.rollbackOfDeploymentId = rollbackOfDeploymentId;
    }

    public Long getComponentId() { return componentId; }
    public Long getEnvironmentId() { return environmentId; }
    public String getEnvironmentType() { return environmentType; }
    public String getVersionLabel() { return versionLabel; }
    public String getCommitHash() { return commitHash; }
    public String getBranch() { return branch; }
    public DeploymentStatus getStatus() { return status; }
    public void setStatus(DeploymentStatus status) { this.status = status; }
    public Long getTriggeredByUserId() { return triggeredByUserId; }
    public String getTriggeredByUsername() { return triggeredByUsername; }
    public Long getRollbackOfDeploymentId() { return rollbackOfDeploymentId; }
    public String getNotes() { return notes; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}
