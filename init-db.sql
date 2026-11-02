-- ==============================================================================
-- DevOpsHub Platform: Shared Database with Schema Isolation (Backstage Pattern)
-- ==============================================================================
-- Single PostgreSQL instance ('devopshub') with dedicated namespace schemas per domain:
--   - projects      (Catalog & Repository Registry)
--   - auth          (User Identity & Security Roles)
--   - environments  (Multi-Stage Infrastructure Targets)
--   - deployments   (Release Pipeline Executions & Audits)
--   - notifications (Multi-Channel Alerts: Email, Slack, In-App, Webhook)
-- ==============================================================================

-- Create namespace schemas
CREATE SCHEMA IF NOT EXISTS projects;
CREATE SCHEMA IF NOT EXISTS auth;
CREATE SCHEMA IF NOT EXISTS environments;
CREATE SCHEMA IF NOT EXISTS deployments;
CREATE SCHEMA IF NOT EXISTS notifications;

-- 1. Projects Schema: Service Catalog & Git Registry
CREATE TABLE IF NOT EXISTS projects.projects (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    slug VARCHAR(255) NOT NULL UNIQUE,
    description VARCHAR(500),
    git_repo_url VARCHAR(255) NOT NULL,
    default_branch VARCHAR(255) NOT NULL DEFAULT 'main',
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

-- 2. Auth Schema: User Identity & Credentials
CREATE TABLE IF NOT EXISTS auth.users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL DEFAULT 'USER',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 3. Environments Schema: Environment Targets & Probes
CREATE TABLE IF NOT EXISTS environments.environments (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(50) NOT NULL,
    server_url VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'HEALTHY',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uk_project_environment_name UNIQUE (project_id, name)
);

-- 4. Deployments Schema: Release Pipeline Runs
CREATE TABLE IF NOT EXISTS deployments.deployments (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL,
    environment_id BIGINT NOT NULL,
    artifact_version VARCHAR(100) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    triggered_by VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_deployment_project_id ON deployments.deployments(project_id);
CREATE INDEX IF NOT EXISTS idx_deployment_environment_id ON deployments.deployments(environment_id);
CREATE INDEX IF NOT EXISTS idx_deployment_status ON deployments.deployments(status);

-- 5. Notifications Schema: Multi-Channel Alerts
CREATE TABLE IF NOT EXISTS notifications.notifications (
    id BIGSERIAL PRIMARY KEY,
    recipient VARCHAR(150) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    channel VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'QUEUED',
    retry_count INT NOT NULL DEFAULT 0,
    sent_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_notification_recipient ON notifications.notifications(recipient);
CREATE INDEX IF NOT EXISTS idx_notification_status ON notifications.notifications(status);
CREATE INDEX IF NOT EXISTS idx_notification_channel ON notifications.notifications(channel);

