CREATE TABLE deployments (
    id                        BIGSERIAL PRIMARY KEY,
    component_id              BIGINT       NOT NULL,
    environment_id            BIGINT       NOT NULL,
    environment_type          VARCHAR(20)  NOT NULL,
    version_label             VARCHAR(100) NOT NULL,
    commit_hash               VARCHAR(40),
    branch                    VARCHAR(100) NOT NULL,
    status                    VARCHAR(20)  NOT NULL,
    triggered_by_user_id      BIGINT       NOT NULL,
    triggered_by_username     VARCHAR(50)  NOT NULL,
    rollback_of_deployment_id BIGINT REFERENCES deployments (id),
    notes                     VARCHAR(500),
    started_at                TIMESTAMPTZ,
    completed_at              TIMESTAMPTZ,
    created_at                TIMESTAMPTZ  NOT NULL,
    updated_at                TIMESTAMPTZ  NOT NULL,
    version                   BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT ck_deployment_status CHECK (status IN
        ('PENDING', 'IN_PROGRESS', 'SUCCEEDED', 'FAILED', 'CANCELLED', 'ROLLED_BACK'))
);
CREATE INDEX idx_deployments_component ON deployments (component_id, created_at DESC);
CREATE INDEX idx_deployments_environment ON deployments (environment_id, created_at DESC);
CREATE INDEX idx_deployments_status ON deployments (status);
-- at most one active (not yet finished) deployment per environment, enforced even under races
CREATE UNIQUE INDEX uk_active_deployment_per_environment ON deployments (environment_id)
    WHERE status IN ('PENDING', 'IN_PROGRESS');

CREATE TABLE deployment_events (
    id            BIGSERIAL PRIMARY KEY,
    deployment_id BIGINT       NOT NULL REFERENCES deployments (id) ON DELETE CASCADE,
    from_status   VARCHAR(20),
    to_status     VARCHAR(20)  NOT NULL,
    message       VARCHAR(500),
    actor         VARCHAR(50)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_deployment_events_deployment ON deployment_events (deployment_id, id);
