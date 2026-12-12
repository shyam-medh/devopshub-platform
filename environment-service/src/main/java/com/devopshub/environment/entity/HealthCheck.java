package com.devopshub.environment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** One recorded probe result (or manual override) for an environment. */
@Entity
@Table(name = "health_checks")
public class HealthCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "environment_id", nullable = false)
    private Long environmentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EnvironmentStatus status;

    @Column(name = "response_ms")
    private Long responseMs;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(length = 300)
    private String message;

    /** SCHEDULED, ON_DEMAND or MANUAL. */
    @Column(nullable = false, length = 20)
    private String source;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;

    protected HealthCheck() {
    }

    public HealthCheck(Long environmentId, EnvironmentStatus status, Long responseMs, Integer httpStatus,
                       String message, String source, Instant checkedAt) {
        this.environmentId = environmentId;
        this.status = status;
        this.responseMs = responseMs;
        this.httpStatus = httpStatus;
        this.message = message != null && message.length() > 300 ? message.substring(0, 300) : message;
        this.source = source;
        this.checkedAt = checkedAt;
    }

    public Long getId() { return id; }
    public Long getEnvironmentId() { return environmentId; }
    public EnvironmentStatus getStatus() { return status; }
    public Long getResponseMs() { return responseMs; }
    public Integer getHttpStatus() { return httpStatus; }
    public String getMessage() { return message; }
    public String getSource() { return source; }
    public Instant getCheckedAt() { return checkedAt; }
}
