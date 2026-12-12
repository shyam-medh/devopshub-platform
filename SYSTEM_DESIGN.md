# DevOpsHub — System Design & Build Plan

> Single source of truth for **what to build, in what order, and when each piece is "done"**.
> Supersedes the service/enum details in `DEVOPSHUB_SPECIFICATION.md` (update or delete that file once you adopt this one).
> Stack: Java 21, Spring Boot 4.x, PostgreSQL 15, Maven multi-module, Docker.

---

## 1. Product definition (decide once, then stop re-deciding)

**DevOpsHub = a small Backstage-style Internal Developer Platform.** Four capabilities, nothing more for v1:

1. **Software Catalog** — register components (services, libraries, websites) with owner, lifecycle, repo URL, dependencies.
2. **Environments** — each component has DEV / STAGING / PRODUCTION targets with a health status.
3. **Deployments** — record and track releases of a component into an environment (state machine + history).
4. **Notifications** — tell the right people when something important happens (deployment finished/failed, env went DOWN).

Plus **Identity** (users, teams, JWT) underneath, and a **Web UI** on top.

**Explicitly out of scope for v1:** plugin system, TechDocs, scaffolder/templates, real CI/CD execution (deployments are *recorded*, with simulated runs), multi-tenancy, service discovery (Eureka), Kubernetes.

### Backstage → DevOpsHub mapping

| Backstage concept | DevOpsHub equivalent | Service |
|---|---|---|
| Software Catalog (Component/System) | `Component` + `System` | catalog-service (today's `project-service`, renamed/evolved) |
| Ownership (User/Group) | `User` + `Team` | auth-service |
| `catalog-info.yaml` ingestion | Import endpoint that parses a repo's `catalog-info.yaml` | catalog-service (v1.1) |
| Deployment / environment plugins | Environment + Deployment records | environment-service, deployment-service |
| Notifications | Notification records + channels | notification-service |
| Frontend app | React SPA | `web/` |

---

## 2. Target architecture

```
                 Browser (React SPA)
                        │
                        ▼
              ┌───────────────────┐
              │   api-gateway     │  :8080  JWT validation, routing, CORS, rate limit, correlation id
              └─────────┬─────────┘
   ┌────────────┬───────┼────────────┬──────────────┐
   ▼            ▼       ▼            ▼              ▼
auth-service  catalog  environment  deployment   notification
   :8082      :8081      :8083        :8084         :8085
   │            │         │            │   ▲          ▲
   │            │         │            │   └── REST ──┘ (validate component/env)
   │            │         │            └──── events ───► notification (async)
   └────────────┴─────────┴──────────────┬─────────────────────────┘
                                          ▼
                              PostgreSQL (one DB, one schema per service)
                              Kafka (introduced in Phase E; outbox first)
```

### Rules that keep it from turning into a mess

1. **A service owns its schema.** No service reads another service's tables. Cross-service data = REST call or event.
2. **IDs only across boundaries.** `deployments.component_id` is a plain `BIGINT`, no foreign key to another schema.
3. **Identity comes from the JWT, never from the request body.** (`triggeredBy` is derived, not supplied.)
4. **Every service is stateless and independently runnable** with only Postgres + env vars.
5. **Everything is configured by env vars** (`${DB_URL}`, `${JWT_SECRET}` …). No secrets in committed YAML.
6. **Schema changes only via Flyway migrations.** `ddl-auto: validate`.

---

## 3. Build strategy — YES, one service at a time, fully

Build **vertical slices**: finish a service end to end before starting the next. "Finished" means the **Definition of Done (DoD)** in §4 is fully checked — not just "endpoints work".

```
Phase 0  Foundation (shared module, Flyway, Docker, CI)       ← do once, ~1 week
Phase A  auth-service                  (everything depends on identity)
Phase B  catalog-service               (the heart of the product)
Phase C  api-gateway                   (now there is something to route + secure)
Phase D  environment-service → deployment-service → notification-service
Phase E  Events (Kafka/outbox) replace the synchronous notification call
Phase F  Web UI (can start earlier against catalog + auth)
Phase G  Observability + deploy (Prometheus/Grafana, compose-all, cloud)
```

Why this order: auth first because every other service needs the token format; catalog second because environments and deployments reference components; gateway third because it needs real services to secure and route; deployment depends on environment + catalog; notification last because it is a consumer.

**Working rule:** never start the next service while the current one has an unchecked DoD item. Park new ideas in §10 instead.

---

## 4. Definition of Done (applies to EVERY service)

- [ ] **Domain**: entities, enums, DTOs (request/response records), validation annotations
- [ ] **Persistence**: Flyway migration `V1__*.sql`, indexes, constraints, `@Version` where concurrent updates matter
- [ ] **API**: REST endpoints below, `201 + Location` on create, pagination on list endpoints (`page,size,sort`), consistent error body
- [ ] **Business rules** enforced in the service layer (uniqueness, state transitions)
- [ ] **Security**: validates JWT (resource server), role checks via `@PreAuthorize`
- [ ] **Tests**: unit (Mockito) + web slice (`@WebMvcTest`) + repository/integration (`@DataJpaTest`/`@SpringBootTest` with **Testcontainers** Postgres) + security tests
- [ ] **Docs**: OpenAPI annotations, endpoint listed in §6
- [ ] **Ops**: Actuator health/info/metrics/prometheus, structured logs with `requestId`, `Dockerfile`, entry in `docker-compose.yml`
- [ ] **CI green**: build + all tests on every push

---

## 5. Phase 0 — Foundation (do first)

| # | Task | Result |
|---|---|---|
| 0.1 | Parent POM with `dependencyManagement`, shared plugin versions, Java 21 | One place for versions |
| 0.2 | `devopshub-common` module: `ApiError`, `GlobalExceptionHandler`, `ResourceNotFoundException`, `DuplicateResourceException`, `PageResponse<T>`, request-id filter, OpenAPI base config | Delete the 5 copy-pasted copies |
| 0.3 | Flyway in every service; port `init-db.sql` into `V1__` per service; set `ddl-auto: validate` | One schema source of truth |
| 0.4 | `.env.example` + externalize `DB_URL/DB_USER/DB_PASSWORD/JWT_SECRET`; remove creds from YAML | No secrets in git |
| 0.5 | Testcontainers base class (`AbstractPostgresIT`) in a `devopshub-test-support` module | Reusable integration tests |
| 0.6 | `.github/workflows/ci.yml`: `mvn -B verify` on push/PR | Automatic safety net |
| 0.7 | `backend/` is your **learning playground, not part of the project**. Leave it where it is, keep it out of the `devopshub/` Maven build and CI, and commit your Phase 10 async work there separately from product commits | Product code lives only in `devopshub/` |
| 0.8 | Reconcile docs: keep this file + `README.md`; archive `PAUSED.md`; mark `PROJECT_CONTEXT.md` as learning log | No contradicting status files |

---

## 6. Service designs

### 6.1 auth-service (`:8082`, schema `auth`) — Phase A

**Responsibility:** users, teams, credentials, token issuance. Owns identity.

**Data model**
```
users        (id, username UK, email UK, password_hash, role, enabled, created_at, updated_at)
teams        (id, name UK, description, created_at)
team_members (team_id, user_id, role_in_team)      -- PK(team_id,user_id); role_in_team: MEMBER|MAINTAINER
refresh_tokens (id, user_id, token_hash UK, expires_at, revoked)
```
Roles: `ADMIN`, `USER` (global). Team role: `MEMBER`, `MAINTAINER`.

**API**
| Method | Route | Access |
|---|---|---|
| POST | `/api/auth/register` | public |
| POST | `/api/auth/login` | public → `{accessToken, refreshToken, expiresIn}` |
| POST | `/api/auth/refresh` | public (valid refresh token) |
| GET | `/api/auth/me` | authenticated |
| GET | `/api/users` | ADMIN (paged) |
| PATCH | `/api/users/{id}/role` | ADMIN |
| GET/POST | `/api/teams` | USER / ADMIN |
| GET | `/api/teams/{id}` | USER |
| POST/DELETE | `/api/teams/{id}/members/{userId}` | ADMIN or team MAINTAINER |

**JWT claims:** `sub` (username), `uid`, `role`, `teams` (list of team names), `iat`, `exp` (15 min). Signed HS256 with `JWT_SECRET` (≥32 bytes) for v1 → asymmetric (RS256 + JWKS endpoint) as an upgrade so other services need only the public key.

**Rules:** BCrypt (strength 10+); registration cannot self-assign ADMIN; seed one admin via env-provided credentials on first boot; lock out after N failed logins (simple counter) — optional.

---

### 6.2 catalog-service (`:8081`, schema `catalog`) — Phase B  *(evolve today's `project-service`)*

**Responsibility:** the software catalog.

**Data model**
```
components (
  id, name UK, slug UK, description,
  kind        ENUM(SERVICE, LIBRARY, WEBSITE, DATA_PIPELINE),
  lifecycle   ENUM(EXPERIMENTAL, PRODUCTION, DEPRECATED),
  status      ENUM(ACTIVE, MAINTENANCE, ARCHIVED),
  git_repo_url, default_branch, tech_stack (text[]), tags (text[]),
  owner_team_id BIGINT NULL,      -- id from auth-service (no FK)
  system_id BIGINT NULL REFERENCES systems(id),
  created_by, created_at, updated_at, version
)
systems (id, name UK, slug UK, description, owner_team_id)       -- group of components (Backstage "System")
component_dependencies (component_id, depends_on_component_id)  -- directed graph, no self-edge, no duplicates
```

**API**
| Method | Route | Access |
|---|---|---|
| GET | `/api/components?q=&kind=&lifecycle=&status=&ownerTeamId=&tag=&page=&size=` | USER |
| GET | `/api/components/{id}` · `/api/components/slug/{slug}` | USER |
| POST | `/api/components` | ADMIN or team MAINTAINER |
| PUT/PATCH | `/api/components/{id}` | ADMIN or owner-team MAINTAINER |
| DELETE | `/api/components/{id}` → soft archive | ADMIN |
| GET | `/api/components/{id}/dependencies` · `/dependents` | USER |
| PUT | `/api/components/{id}/dependencies` | owner team |
| GET/POST | `/api/systems` | USER / ADMIN |
| POST | `/api/components/import` `{repoUrl}` (v1.1) | ADMIN — reads `catalog-info.yaml` |

**Rules:** slug auto-generated from name if omitted; reject dependency cycles (DFS check) and self-reference; archived components cannot be modified except un-archived; `@Version` for optimistic locking; emits `ComponentArchived` (Phase E).

---

### 6.3 api-gateway (`:8080`) — Phase C

**Responsibility:** single entry point. **Replace the hand-rolled `ProxyRoutingService`** with **Spring Cloud Gateway** (reactive) or Gateway MVC.

- Routes: `/api/auth/**, /api/users/**, /api/teams/**` → auth; `/api/components/**, /api/systems/**` → catalog; `/api/environments/**` + `/api/components/*/environments/**` → environment; `/api/deployments/**` + `/api/components/*/deployments/**` → deployment; `/api/notifications/**` → notification.
- Cross-cutting filters: **JWT validation** (reject 401 before routing; whitelist `/api/auth/login|register|refresh`, swagger, actuator health), forward `X-User-Id`/`X-User-Roles` headers, **correlation id**, CORS (UI origin), rate limiting (per-IP/per-user), timeouts, circuit breaker with JSON fallback.
- Aggregated Swagger UI (links to each service's `/v3/api-docs`).
- Downstream services **must still validate the JWT** (defence in depth) and must not be published on host ports in the full compose setup — only the gateway is.

---

### 6.4 environment-service (`:8083`, schema `environments`) — Phase D1

**Data model**
```
environments (
  id, component_id BIGINT NOT NULL,                 -- id from catalog (no FK)
  type ENUM(DEV, STAGING, PRODUCTION), name,
  server_url, health_check_path DEFAULT '/actuator/health',
  status ENUM(UNKNOWN, HEALTHY, DEGRADED, DOWN),
  last_checked_at, last_status_change_at, version, created_at, updated_at,
  UNIQUE(component_id, type)
)
environment_health_history (id, environment_id, status, response_ms, checked_at)   -- optional v1.1
```

**API**
| Method | Route | Access |
|---|---|---|
| GET | `/api/components/{componentId}/environments` | USER |
| POST | `/api/components/{componentId}/environments` | owner team / ADMIN (validates component exists via catalog) |
| GET | `/api/environments/{id}` | USER |
| PUT | `/api/environments/{id}` | owner team / ADMIN |
| PATCH | `/api/environments/{id}/status` | ADMIN (manual override) |
| POST | `/api/environments/{id}/check` | USER (trigger on-demand probe) |
| DELETE | `/api/environments/{id}` | ADMIN |

**Behaviour:** a `@Scheduled` health probe (Phase 10 skill) calls each environment's health URL with a timeout, maps result → status, records history, and **publishes `EnvironmentStatusChanged`** only when status actually changes. Probes run on the bounded async executor you already designed.

---

### 6.5 deployment-service (`:8084`, schema `deployments`) — Phase D2

**Data model**
```
deployments (
  id, component_id, environment_id,
  version_label VARCHAR(100),      -- e.g. "1.4.2" or image tag
  commit_hash VARCHAR(40), branch,
  status ENUM(PENDING, IN_PROGRESS, SUCCEEDED, FAILED, CANCELLED, ROLLED_BACK),
  triggered_by_user_id BIGINT, triggered_by_username,     -- from JWT
  rollback_of_deployment_id BIGINT NULL,
  notes, created_at, started_at, completed_at, version
)
deployment_events (id, deployment_id, from_status, to_status, message, at)   -- audit trail + "logs"
```

**State machine (enforce in one place — an enum with allowed transitions)**
```
PENDING ─► IN_PROGRESS ─► SUCCEEDED ─► ROLLED_BACK
   │            └────────► FAILED
   └──► CANCELLED (from PENDING or IN_PROGRESS)
Terminal: FAILED, CANCELLED, ROLLED_BACK (SUCCEEDED may only → ROLLED_BACK)
```

**API**
| Method | Route | Access |
|---|---|---|
| POST | `/api/components/{componentId}/deployments` `{environmentId, versionLabel, commitHash, branch}` | USER with rights on component (PRODUCTION env ⇒ ADMIN/MAINTAINER only) |
| GET | `/api/components/{componentId}/deployments?environmentId=&status=&page=` | USER |
| GET | `/api/deployments/{id}` (+ `/events`) | USER |
| POST | `/api/deployments/{id}/transition` `{to, message}` | system/ADMIN |
| POST | `/api/deployments/{id}/rollback` | ADMIN/MAINTAINER |

**Rules:** component and environment validated through catalog/environment REST clients (**timeouts + Resilience4j retry/circuit-breaker**); environment must belong to component; block deploying to an environment whose status is `DOWN` unless `force`; at most one `IN_PROGRESS` per environment; **simulated pipeline runner** (`@Async`) moves PENDING→IN_PROGRESS→SUCCEEDED/FAILED with delay and writes `deployment_events`; every terminal transition emits `DeploymentCompleted`/`DeploymentFailed`.

---

### 6.6 notification-service (`:8085`, schema `notifications`) — Phase D3

**Data model**
```
notifications (id, recipient_user_id, recipient_name, title, message, type, channel ENUM(IN_APP, EMAIL, WEBHOOK, SLACK),
               status ENUM(QUEUED, SENT, FAILED, READ), retry_count, link, created_at, sent_at, read_at)
subscriptions (id, user_id, event_type, channel)          -- who wants what (v1.1)
```

**API**
| Method | Route | Access |
|---|---|---|
| GET | `/api/notifications?unread=&page=` | current user's only |
| PATCH | `/api/notifications/{id}/read` · POST `/api/notifications/read-all` | owner |
| GET | `/api/notifications/unread-count` | owner |
| POST | `/api/notifications` (internal send) | service-to-service only |

**Behaviour:** phase D = REST-triggered (deployment-service calls it, **non-blocking, failure never rolls back the deployment**). Phase E = consumes events instead. Dispatcher is `@Async` with retry + backoff (`retry_count`), `IN_APP` first, `EMAIL` via Mailpit/MailHog locally, `WEBHOOK` for Slack-style posts. Recipient resolution: deployment triggerer + owner team members.

---

### 6.7 web (`web/`, React + Vite + TypeScript) — Phase F

Pages: Login · **Catalog** (search/filter table, component detail with tabs: Overview, Dependencies graph, Environments, Deployments) · **Deploy** dialog · **Teams** · **Notifications** bell · Admin (users). Talks only to the gateway. Use TanStack Query, a generated API client from the OpenAPI specs, JWT in memory + refresh token in an httpOnly cookie or secure storage.

---

## 7. Cross-service flows

**Create component:** UI → gateway(JWT ok) → catalog `POST /components` → 201.

**Trigger deployment**
```
UI → gateway → deployment-service
   ├─ read user from JWT (triggeredBy)
   ├─ GET catalog /components/{id}            (exists? not ARCHIVED?)
   ├─ GET environment /environments/{id}      (belongs to component? not DOWN?)
   ├─ INSERT deployment PENDING + event
   └─ return 202/201 with Location
async runner: PENDING → IN_PROGRESS → SUCCEEDED|FAILED  (writes events)
   └─ terminal → publish event (Phase E) / POST notification (Phase D)
```

**Archive component:** catalog sets ARCHIVED → emits `ComponentArchived` → environment-service marks envs `UNKNOWN`/disabled, deployment-service rejects new deploys (until events exist, deployment-service already rejects because catalog says ARCHIVED).

### Event catalogue (Phase E — Kafka, with transactional outbox)

| Topic | Producer | Consumers | Payload (key fields) |
|---|---|---|---|
| `component.archived` | catalog | environment, deployment | componentId |
| `environment.status-changed` | environment | notification | environmentId, componentId, from, to |
| `deployment.completed` / `deployment.failed` | deployment | notification | deploymentId, componentId, environmentId, status, triggeredBy |
| `user.deleted` (optional) | auth | notification | userId |

Use an **outbox table** per producing service (written in the same transaction, relayed by a scheduled publisher) so a Kafka outage never loses or blocks a business operation.

---

## 8. Cross-cutting standards

| Topic | Standard |
|---|---|
| Error body | `{timestamp, status, error, code, message, path, requestId, fieldErrors[]}` (from `devopshub-common`) |
| Pagination | `?page=0&size=20&sort=createdAt,desc` → `{content, page, size, totalElements, totalPages}` |
| Versioning | URL prefix stays `/api/...` for v1; breaking changes ⇒ `/api/v2/...` |
| Timestamps | `Instant`/`timestamptz`, UTC everywhere |
| Logging | JSON logs with `requestId`, `userId`, `service`; never log tokens/passwords |
| Tracing/metrics | Micrometer + OpenTelemetry; Prometheus scrape; Grafana dashboard per service (RED metrics) |
| Config | Spring profiles `local`, `docker`, `prod`; env vars override |
| Security | Validate JWT at gateway **and** each service; least-privilege roles; CORS only for UI origin; rate limit on `/login` |
| Naming | package `com.devopshub.<service>`; DTOs are `record`s; entities never leave the service layer |
| Testing pyramid | many unit → fewer slice → Testcontainers integration per service → one cross-service smoke test in CI (compose up, hit gateway) |

---

## 9. Repository layout (target)

```
spring boot/
├── SYSTEM_DESIGN.md              ← this file
├── README.md
├── docs/                         ← ADRs (architecture decision records), diagrams
├── notes/                        ← your learning notes (keep)
├── backend/                      ← learning playground (NOT part of the product; not built by CI)
├── .github/workflows/ci.yml
├── devopshub/
│   ├── pom.xml                   (parent + dependencyManagement)
│   ├── devopshub-common/
│   ├── devopshub-test-support/
│   ├── auth-service/
│   ├── catalog-service/
│   ├── environment-service/
│   ├── deployment-service/
│   ├── notification-service/
│   ├── api-gateway/
│   ├── docker-compose.yml        (postgres, kafka, all services, mailpit, prometheus, grafana)
│   └── .env.example
└── web/                          (React SPA)
```

---

## 10. Milestones & checklist

- [ ] **M0 Foundation** — §5 complete, CI green
- [ ] **M1 Identity** — auth-service DoD ✔, login returns JWT, seeded admin
- [ ] **M2 Catalog** — catalog-service DoD ✔, dependency graph + search
- [ ] **M3 Secured edge** — gateway on Spring Cloud Gateway, JWT enforced, other services unreachable directly in compose
- [ ] **M4 Delivery loop** — environment + deployment services DoD ✔, simulated pipeline, state machine
- [ ] **M5 Alerts** — notification-service DoD ✔, in-app bell works end to end
- [ ] **M6 Events** — Kafka + outbox replaces sync notification call
- [ ] **M7 UI** — React app covers login, catalog, deploy, notifications
- [ ] **M8 Ship it** — full `docker compose up`, Prometheus/Grafana, deploy to a cloud VM/ECS

**Parking lot (do NOT build before M8):** `catalog-info.yaml` import polish, TechDocs, scaffolder templates, plugin system, Eureka/Consul, Kubernetes/Helm, SSO/OIDC (Keycloak), multi-tenancy.

---

## 11. Immediate next actions (this week)

1. Do **Phase 0** items 0.1 → 0.8 (small, unblock everything).
2. Rename `project-service` → `catalog-service`; start **auth-service** DoD from §6.1 (add teams + refresh tokens + `/me` + `@PreAuthorize`).
3. Write the first **Testcontainers** integration test in auth-service and keep CI green from then on.
4. Only after auth-service DoD is fully checked, begin catalog-service.
