# DevOpsHub — System Design

DevOpsHub is an **Internal Developer Platform (IDP)**: a catalog of what an engineering organisation runs, where it
runs, how healthy it is, and how it is released. This document records the design, the rules the code enforces, and
what is planned next. (Status legend: ✅ built and tested · 🔜 planned.)

---

## 1. Scope

| Capability | Service | Status |
|---|---|---|
| Identity, teams, tokens | auth-service | ✅ |
| Service catalog, systems, dependency graph, import | catalog-service | ✅ |
| Environments + health probing | environment-service | ✅ |
| Deployments, pipeline, rollback | deployment-service | ✅ |
| Notifications (inbox, webhook) | notification-service | ✅ |
| Edge: routing, auth, CORS, rate limits, platform status | api-gateway | ✅ |
| Shared library / test support / CI / Docker | common, test-support, `ci.yml`, compose | ✅ |
| Event bus (Kafka) + outbox replacing REST callbacks | — | 🔜 |
| Web UI | `web/` | 🔜 |
| Metrics/tracing stack (Prometheus, Grafana, OpenTelemetry) | — | 🔜 |
| Cloud deployment | — | 🔜 |

Out of scope for v1: plugin system, TechDocs, scaffolder/templates, real CI/CD execution (the pipeline is simulated
behind one class), multi-tenancy, Kubernetes.

## 2. Architecture

```
Client ─► api-gateway :8080 ─┬─► auth-service         :8082  schema auth
                             ├─► catalog-service      :8081  schema catalog
                             ├─► environment-service  :8083  schema environments
                             ├─► deployment-service   :8084  schema deployments
                             └─► notification-service :8085  schema notifications
                              PostgreSQL (one database, one schema per service)
```

Rules the code follows:

1. **A service owns its schema.** Flyway migrations per service; `ddl-auto: validate`. Cross-service references are
   plain ids (no foreign keys across schemas).
2. **Identity comes from the token, never from the request body.** JWT (HS256) claims: `sub`, `uid`, `role`,
   `teams` (all team ids), `maintains` (team ids where the user is MAINTAINER). Every service validates the token.
3. **Service-to-service calls** forward the caller's bearer token and correlation id, use bounded timeouts, and map
   failures to a clean 503. The one system-initiated call (deployment → notification) uses a shared
   `X-Internal-Api-Key`; `/api/internal/**` is not routed by the gateway.
4. **No database connection is held during an HTTP call.** Orchestrating methods are not transactional; state
   changes go through small transactional beans.
5. **Secrets only from the environment.** Non-`local` profiles refuse to start without `JWT_SECRET` (≥ 32 bytes),
   `DB_*`, and `INTERNAL_API_KEY`.
6. **One error contract** (`ApiError`: status, code, message, path, requestId, fieldErrors) and one pagination
   envelope (`{content, page, size, totalElements, totalPages}`).

## 3. Domain rules

### Identity (auth-service)
* Self-registration always creates role `USER`. Only an ADMIN can change roles or enable/disable users; the last
  enabled ADMIN can never be demoted or disabled. First admin is seeded from `ADMIN_USERNAME`/`ADMIN_PASSWORD`.
* Access tokens last 15 minutes. Refresh tokens are opaque, stored hashed, rotated on use; re-using a rotated token
  revokes every session of that user. 5 failed logins lock the account for 15 minutes.
* Teams have `MEMBER` / `MAINTAINER` members. ADMIN or a team's maintainer manages its members; a team always keeps
  at least one maintainer.

### Catalog (catalog-service)
* A component has kind (`SERVICE`, `LIBRARY`, `WEBSITE`, `DATA_PIPELINE`), lifecycle (`EXPERIMENTAL`, `PRODUCTION`,
  `DEPRECATED`), status (`ACTIVE`, `MAINTENANCE`, `ARCHIVED`), owner team, optional system, tags, tech stack.
* Create/edit/archive: ADMIN or maintainer of the owning team. Ownership can only be transferred to a team you
  maintain. Delete = archive (hidden from default search, read-only until restored).
* Dependencies are replaced as a set; self-references, archived targets and cycles are rejected. `/impact` returns
  the transitive dependents ("blast radius").
* `POST /api/components/import` reads `catalog-info.yaml` from a GitHub repo (HTTPS, allow-listed host, no redirects,
  64 KB cap, safe YAML parsing).

### Environments (environment-service)
* One environment per component per type (`DEV`, `STAGING`, `PRODUCTION`). Mutations: ADMIN or maintainer of the
  component's owner team (looked up in catalog-service). Server URLs are SSRF-guarded (no credentials, no
  link-local/metadata addresses).
* A scheduled probe (parallel, bounded) GETs `serverUrl + healthCheckPath`: 2xx = `HEALTHY` (`DEGRADED` if slow),
  anything else = `DOWN`. Each probe is recorded; a status change publishes an event. Manual override exists and is
  replaced by the next probe.

### Deployments (deployment-service)
```
PENDING ─► IN_PROGRESS ─► SUCCEEDED ─► ROLLED_BACK
   │            ├────────► FAILED
   └────────────►└────────► CANCELLED          (FAILED, CANCELLED, ROLLED_BACK are terminal)
```
* Trigger: PRODUCTION needs ADMIN/maintainer of the owner team; DEV/STAGING any member of the owner team. A `DOWN`
  environment blocks deploys unless a maintainer passes `force`. Only one active deployment per environment
  (enforced by a partial unique index).
* Cancel: the triggerer, a maintainer or ADMIN. Rollback: maintainer/ADMIN, only for the deployment currently
  running, redeploys the previous successful *different* version and links back via `rollbackOfDeploymentId`.
* Every status change is validated, timestamped and appended to an audit trail that doubles as the pipeline log.
  After commit, the triggerer is notified (failures never affect the deployment).
* The pipeline is a simulated async runner (`PipelineRunner`); a version label containing `fail` fails on purpose.

### Notifications (notification-service)
* In-app notifications are delivered on arrival and are strictly private to their recipient. Webhook notifications
  are queued and retried with exponential backoff (30 s, 60 s, 120 s …) up to a maximum, then `FAILED`.

## 4. API summary (through the gateway)

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/{register,login,refresh,logout}` · `GET /api/auth/me` |
| Users (ADMIN) | `GET /api/users` · `PATCH /api/users/{id}/{role,enabled}` |
| Teams | `GET/POST /api/teams` · `GET/PUT/DELETE /api/teams/{id}` · `POST/PUT/DELETE /api/teams/{id}/members[/{userId}]` |
| Components | `GET/POST /api/components` · `GET/PUT /api/components/{id}` · `GET /api/components/slug/{slug}` · `PATCH …/status` · `DELETE` (archive) · `GET/PUT …/dependencies` · `GET …/dependents` · `GET …/impact` · `POST /api/components/import` |
| Systems | `GET/POST /api/systems` · `GET/PUT/DELETE /api/systems/{id}` |
| Environments | `GET/POST /api/components/{id}/environments` · `GET /api/environments` (fleet) · `GET/PUT/DELETE /api/environments/{id}` · `POST …/check` · `PATCH …/status` · `GET …/health-history` |
| Deployments | `POST/GET /api/components/{id}/deployments` · `GET …/deployments/current` · `GET /api/deployments/{id}[/events]` · `POST …/{cancel,rollback,transition}` |
| Notifications | `GET /api/notifications` · `GET …/unread-count` · `PATCH …/{id}/read` · `POST …/read-all` · `DELETE …/{id}` |
| Platform | `GET /api/gateway/status` (public) |

## 5. Testing & delivery

* Unit tests (Mockito/AssertJ) for rules; Testcontainers PostgreSQL integration tests per service (real Flyway
  migrations + Hibernate `validate`) for every endpoint family and permission rule; gateway routing test against
  stub downstreams.
* `mvn verify` runs everything; `.github/workflows/ci.yml` does the same on every push/PR and builds all images.
* `docker compose up --build` starts the whole platform; only the gateway is published.

## 6. Roadmap

1. **Events**: Kafka + transactional outbox. `EnvironmentStatusChanged`, `DeploymentFinished`, `ComponentArchived`
   replace the direct REST notification call and let services react (e.g. block deploys to archived components).
2. **Web UI** (React + TypeScript against the gateway): catalog, component page (environments, deployments, graph),
   deploy dialog, notifications bell, admin.
3. **Observability**: Prometheus + Grafana dashboards (metrics endpoints already exposed), OpenTelemetry tracing.
4. **Hardening**: asymmetric JWT signing (RS256 + JWKS), Redis-backed rate limiting for multiple gateway instances,
   resilience4j circuit breakers on service clients.
5. **Ship**: cloud deployment (container registry + managed Postgres), real CI/CD integration behind `PipelineRunner`.
