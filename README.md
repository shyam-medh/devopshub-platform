
# DevOpsHub: Enterprise Developer Operations Platform 🚀

[![Java](https://img.shields.io/badge/Java-21-orange.svg)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.1-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-blue.svg)](https://www.postgresql.org/)
[![Docker](https://img.shields.io/badge/Docker%20Compose-Ready-blue.svg)](https://www.docker.com/)
[![Tests](https://img.shields.io/badge/Tests-40%20Passed-success.svg)]()

> **DevOpsHub** is a cloud-native **Internal Developer Platform (IDP) and Control Plane** inspired by Spotify Backstage. It centralizes service cataloging, multi-stage infrastructure monitoring, release pipeline executions, and multi-channel incident alerting across engineering teams.

---

## 🏛️ System Architecture

```mermaid
flowchart TD
    Client["Web UI / Developer CLI / CI-CD"] -->|HTTP :8080| GW["api-gateway :8080"]

    subgraph Ingress["Platform Ingress & Security"]
        GW -->|X-DevOpsHub-Request-Id| TRACE["Distributed Tracing"]
        GW -->|Global CORS & Reverse Proxy| PROXY["Proxy Routing Engine"]
    end

    subgraph Fleet["Microservices Fleet"]
        PROXY -->|/api/projects/**| PS["project-service :8081"]
        PROXY -->|/api/auth/**| AS["auth-service :8082"]
        PROXY -->|/api/environments/**| ES["environment-service :8083"]
        PROXY -->|/api/deployments/**| DS["deployment-service :8084"]
        PROXY -->|/api/notifications/**| NS["notification-service :8085"]
    end

    subgraph Orchestration["Inter-Service Orchestration"]
        DS -->|1. Validate Project| PS
        DS -->|2. Validate Environment| ES
        DS -->|3. Dispatch Release Alerts| NS
    end

    subgraph Storage["Shared Database (Backstage Pattern)"]
        DB[("PostgreSQL: devopshub")]
    end

    PS -->|Schema: projects| DB
    AS -->|Schema: auth| DB
    ES -->|Schema: environments| DB
    DS -->|Schema: deployments| DB
    NS -->|Schema: notifications| DB
```

---

## 📦 Microservices Directory


| Service                    | Port   | Database Schema | Responsibility                                                                                            |
| ---------------------------- | -------- | ----------------- | ----------------------------------------------------------------------------------------------------------- |
| **`api-gateway`**          | `8080` | N/A             | Central ingress reverse proxy, distributed tracing (`X-DevOpsHub-Request-Id`), and global CORS.           |
| **`project-service`**      | `8081` | `projects`      | Service catalog, Git repository registry, project lifecycle status (`ACTIVE`, `MAINTENANCE`, `ARCHIVED`). |
| **`auth-service`**         | `8082` | `auth`          | User identity, BCrypt password hashing, and JWT token issuance.                                           |
| **`environment-service`**  | `8083` | `environments`  | Infrastructure targets (`DEVELOPMENT`, `STAGING`, `PRODUCTION`), server URLs, and health state.           |
| **`deployment-service`**   | `8084` | `deployments`   | Release pipeline executions, deployment state machine, and peer-service validation.                       |
| **`notification-service`** | `8085` | `notifications` | Multi-channel alert dispatching (Email, Slack, In-App, Webhooks).                                         |

---

## 🚀 Quickstart & Local Setup

### Prerequisites

- Java 21+
- Maven 3.9+
- Docker & Docker Compose

### 1. Boot Database with Isolated Schemas

```bash
docker compose up -d
```

*Automatically initializes the single `devopshub` PostgreSQL database with all 5 isolated namespace schemas (`projects`, `auth`, `environments`, `deployments`, `notifications`).*

### 2. Build & Run Tests Across All 6 Microservices

```bash
mvn clean test
```

*Executes all 40 automated unit, slice, and mockito tests.*

### 3. Start the API Gateway

```bash
cd api-gateway
mvn spring-boot:run
```

*Access Gateway Diagnostics and Route Directory at `http://localhost:8080/api/gateway/status`.*
