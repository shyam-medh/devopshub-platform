package com.devopshub.environment.entity;

import com.devopshub.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "environments")
public class Environment extends BaseEntity {

    /** id of the component in catalog-service (no foreign key across services). */
    @Column(name = "component_id", nullable = false)
    private Long componentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EnvironmentType type;

    @Column(name = "server_url", nullable = false)
    private String serverUrl;

    @Column(name = "health_check_path", nullable = false, length = 200)
    private String healthCheckPath = "/actuator/health";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EnvironmentStatus status = EnvironmentStatus.UNKNOWN;

    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Column(name = "last_status_change_at")
    private Instant lastStatusChangeAt;

    @Column(name = "last_response_ms")
    private Long lastResponseMs;

    protected Environment() {
    }

    public Environment(Long componentId, EnvironmentType type, String serverUrl, String healthCheckPath) {
        this.componentId = componentId;
        this.type = type;
        this.serverUrl = serverUrl;
        this.healthCheckPath = healthCheckPath;
    }

    /** Applies a status and tracks when it actually changed. Returns true if the status changed. */
    public boolean applyStatus(EnvironmentStatus newStatus, Instant at, Long responseMs) {
        boolean changed = this.status != newStatus;
        if (changed) {
            this.lastStatusChangeAt = at;
        }
        this.status = newStatus;
        this.lastCheckedAt = at;
        this.lastResponseMs = responseMs;
        return changed;
    }

    public Long getComponentId() { return componentId; }
    public EnvironmentType getType() { return type; }
    public String getServerUrl() { return serverUrl; }
    public void setServerUrl(String serverUrl) { this.serverUrl = serverUrl; }
    public String getHealthCheckPath() { return healthCheckPath; }
    public void setHealthCheckPath(String healthCheckPath) { this.healthCheckPath = healthCheckPath; }
    public EnvironmentStatus getStatus() { return status; }
    public Instant getLastCheckedAt() { return lastCheckedAt; }
    public Instant getLastStatusChangeAt() { return lastStatusChangeAt; }
    public Long getLastResponseMs() { return lastResponseMs; }
}
