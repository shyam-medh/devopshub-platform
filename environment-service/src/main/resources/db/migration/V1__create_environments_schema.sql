CREATE TABLE environments (
    id                      BIGSERIAL PRIMARY KEY,
    component_id            BIGINT       NOT NULL,
    type                    VARCHAR(20)  NOT NULL,
    server_url              VARCHAR(255) NOT NULL,
    health_check_path       VARCHAR(200) NOT NULL DEFAULT '/actuator/health',
    status                  VARCHAR(20)  NOT NULL DEFAULT 'UNKNOWN',
    last_checked_at         TIMESTAMPTZ,
    last_status_change_at   TIMESTAMPTZ,
    last_response_ms        BIGINT,
    created_at              TIMESTAMPTZ  NOT NULL,
    updated_at              TIMESTAMPTZ  NOT NULL,
    version                 BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_environment_component_type UNIQUE (component_id, type),
    CONSTRAINT ck_environment_type CHECK (type IN ('DEV', 'STAGING', 'PRODUCTION')),
    CONSTRAINT ck_environment_status CHECK (status IN ('UNKNOWN', 'HEALTHY', 'DEGRADED', 'DOWN'))
);
CREATE INDEX idx_environments_component ON environments (component_id);
CREATE INDEX idx_environments_status ON environments (status);

CREATE TABLE health_checks (
    id             BIGSERIAL PRIMARY KEY,
    environment_id BIGINT       NOT NULL REFERENCES environments (id) ON DELETE CASCADE,
    status         VARCHAR(20)  NOT NULL,
    response_ms    BIGINT,
    http_status    INT,
    message        VARCHAR(300),
    source         VARCHAR(20)  NOT NULL,
    checked_at     TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_health_checks_env_time ON health_checks (environment_id, checked_at DESC);
CREATE INDEX idx_health_checks_time ON health_checks (checked_at);
