CREATE TABLE systems (
    id            BIGSERIAL PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    slug          VARCHAR(100) NOT NULL,
    description   VARCHAR(500),
    owner_team_id BIGINT,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    version       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_systems_name UNIQUE (name),
    CONSTRAINT uk_systems_slug UNIQUE (slug)
);

CREATE TABLE components (
    id             BIGSERIAL PRIMARY KEY,
    name           VARCHAR(100) NOT NULL,
    slug           VARCHAR(100) NOT NULL,
    description    VARCHAR(500),
    kind           VARCHAR(20)  NOT NULL,
    lifecycle      VARCHAR(20)  NOT NULL,
    status         VARCHAR(20)  NOT NULL,
    git_repo_url   VARCHAR(255) NOT NULL,
    default_branch VARCHAR(100) NOT NULL DEFAULT 'main',
    owner_team_id  BIGINT,
    system_id      BIGINT REFERENCES systems (id),
    created_by     VARCHAR(50)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL,
    version        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_components_name UNIQUE (name),
    CONSTRAINT uk_components_slug UNIQUE (slug),
    CONSTRAINT ck_components_kind CHECK (kind IN ('SERVICE', 'LIBRARY', 'WEBSITE', 'DATA_PIPELINE')),
    CONSTRAINT ck_components_lifecycle CHECK (lifecycle IN ('EXPERIMENTAL', 'PRODUCTION', 'DEPRECATED')),
    CONSTRAINT ck_components_status CHECK (status IN ('ACTIVE', 'MAINTENANCE', 'ARCHIVED'))
);
CREATE INDEX idx_components_owner ON components (owner_team_id);
CREATE INDEX idx_components_system ON components (system_id);
CREATE INDEX idx_components_status ON components (status);
CREATE INDEX idx_components_kind ON components (kind);

CREATE TABLE component_tags (
    component_id BIGINT      NOT NULL REFERENCES components (id) ON DELETE CASCADE,
    tag          VARCHAR(30) NOT NULL,
    PRIMARY KEY (component_id, tag)
);
CREATE INDEX idx_component_tags_tag ON component_tags (tag);

CREATE TABLE component_tech_stack (
    component_id BIGINT      NOT NULL REFERENCES components (id) ON DELETE CASCADE,
    tech         VARCHAR(50) NOT NULL,
    PRIMARY KEY (component_id, tech)
);

CREATE TABLE component_dependencies (
    component_id  BIGINT NOT NULL REFERENCES components (id) ON DELETE CASCADE,
    depends_on_id BIGINT NOT NULL REFERENCES components (id) ON DELETE CASCADE,
    PRIMARY KEY (component_id, depends_on_id),
    CONSTRAINT ck_no_self_dependency CHECK (component_id <> depends_on_id)
);
CREATE INDEX idx_dependencies_target ON component_dependencies (depends_on_id);
