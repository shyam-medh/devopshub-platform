# DevOpsHub — Internal Developer Platform

DevOpsHub is a self-hosted **Internal Developer Platform**: one place where engineering teams register what they
run, see where it runs and whether it is healthy, ship releases with guard-rails, and get told what happened.

| Capability | What you get |
|---|---|
| **Service catalog** | Components (services, libraries, websites, pipelines), systems, ownership by team, tags, search, a cycle-checked dependency graph and a *blast-radius* view ("what breaks if this goes down"), `catalog-info.yaml` import |
| **Environments** | DEV / STAGING / PRODUCTION targets per component with scheduled health probing, history and status-change events |
| **Deployments** | Release state machine, one active deploy per environment, role rules per environment, DOWN-environment guard, cancel, one-click rollback, full audit trail, "what is running where" |
| **Notifications** | Per-user inbox (unread/read), retrying webhook channel (Slack-compatible) |
| **Identity & access** | Users, teams with maintainer/member roles, JWT access tokens, rotating refresh tokens, login lockout |

## Architecture

```mermaid
flowchart LR
    UI["Web UI / CLI / CI"] --> GW["api-gateway :8080<br/>JWT check · CORS · rate limit"]
    GW --> AUTH["auth-service :8082"]
    GW --> CAT["catalog-service :8081"]
    GW --> ENV["environment-service :8083"]
    GW --> DEP["deployment-service :8084"]
    GW --> NOT["notification-service :8085"]
    ENV -- "component lookup" --> CAT
    DEP -- "component / environment lookup" --> CAT
    DEP --> ENV
    DEP -- "internal API key" --> NOT
    AUTH & CAT & ENV & DEP & NOT --> DB[("PostgreSQL<br/>one schema per service")]
```

* Each service owns its schema (Flyway migrations, `ddl-auto: validate`) and never reads another service's tables.
* Identity travels in a signed JWT (user id, role, team ids, maintained team ids). Every service validates it —
  the gateway is not the only line of defence.
* Only the gateway is published by `docker compose`; `/api/internal/**` is never routed.

## Quick start

Requirements: Docker. (For development: JDK 21 and Maven 3.9+.)

```bash
cp .env.example .env        # then edit the secrets (JWT_SECRET must be 32+ bytes)
docker compose up --build
```

```bash
# log in as the seeded admin (ADMIN_USERNAME / ADMIN_PASSWORD from .env)
curl -s localhost:8080/api/auth/login -H 'Content-Type: application/json' \
     -d '{"username":"admin","password":"<your ADMIN_PASSWORD>"}'
```

* Platform health: `GET http://localhost:8080/api/gateway/status`
* API docs per service: `/swagger-ui.html` on each service's port when running it locally.

## Develop

```bash
mvn verify                     # unit tests + Testcontainers integration tests (needs Docker)
mvn -pl auth-service spring-boot:run     # local profile: DB 127.0.0.1:5432, dev-only secrets
```

Each service has a `local` profile (`application-local.yaml`) with development-only defaults; every other
profile requires `DB_*`, `JWT_SECRET`, `INTERNAL_API_KEY` from the environment.

## Repository layout

```
devopshub-common/        shared error model, JWT security, request-id, base entity, service HTTP clients
devopshub-test-support/  Testcontainers PostgreSQL base class for integration tests
auth-service/            users, teams, tokens
catalog-service/         components, systems, dependencies, import
environment-service/     environments + health probing
deployment-service/      deployments, pipeline, rollback
notification-service/    inbox + webhook channel
api-gateway/             edge: routing, auth, CORS, rate limiting, platform status
SYSTEM_DESIGN.md         design, rules and roadmap
```

See [SYSTEM_DESIGN.md](SYSTEM_DESIGN.md) for the domain rules, API summary and what is planned next.
