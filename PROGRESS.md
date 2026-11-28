# Project Progress & Session Resume Tracker

> **Purpose:** Single source of truth for live implementation progress, verified environment state, parallel execution waves, and session handoff.
> **How to Resume in a New Chat:** Tell the assistant: *"Read `PROJECT_PLAN.md` and `PROGRESS.md`, then continue from the Next Action below."*

---

## 1. Current Resume Pointer

- **Active Phase:** `Phase 3 (Wave 2: Payment, Shipping, Notification + Full Saga) & Phase 4 (Angular 19 UI)`
- **Last Completed Milestone:** **Phase 1 (Core) & Phase 2 (Pack A) DONE + Gate 1 & Gate 2 PASSED** — All 11 Maven modules packaged cleanly (`194/194` unit/WebMvc tests passed), and live E2E verification against `192.168.0.200` (`ecom-postgres`, `ecom-redis`, `ecom-kafka`) passed across 3 batches (`Batch 1: Auth + User + Gateway`, `Batch 2A: Catalog CQRS + Inventory + Storefront BFF`, `Batch 2B: Cart Merge + Order CQRS + Idempotency`).
- **Next Exact Action:**
  Launch **Parallel Wave 2** (4 subagents):
  1. `services/payment-service` (`:8087`, DB `payment_db`)
  2. `services/shipping-service` (`:8089`, DB `shipping_db`)
  3. `services/notification-service` (`:8088`, DB `notification_db`)
  4. `frontend/ecommerce-ui` (Angular Storefront & Admin Portal) — *or wire full Saga compensations in `order-service` + run Gate 3.*

---

## 2. Verified Environment Snapshot

| Target | Details | Status |
| :--- | :--- | :--- |
| **Dev Host (Windows)** | `F:\E-Commerce-Platform`, Java `21.0.13.1` (Temurin), Maven `3.9.16`, Node `v26.13.1`, npm `11.20.0`, Angular CLI `22.3.0`, Git `2.56.1` | `READY` |
| **Remote Docker VM (`tanvirdev`)** | Ubuntu `26.04.1 LTS`, 2 vCPUs, `3.3 GiB` RAM (`1.6 GiB` swap), `8.5 GiB` free on `/` | `READY` |
| **VM Network / SSH** | Static IP **`192.168.0.200/24`** (gw `192.168.0.1`), passwordless SSH `tanvir@192.168.0.200` via `id_ed25519` | `READY` |
| **VM Docker Runtime** | Docker `29.9.2`, Docker Compose `v5.6.1`, user `tanvir` in `docker` group, old containers removed (`docker ps -a` clean) | `READY` |

---

## 3. Recommended Parallel Execution Strategy (3–4 Agents Max per Wave)

> **Why 3–4 parallel agents?** Balances coding speed on Windows with 2-vCPU / 4 GB RAM limits on `192.168.0.200` and avoids Maven `~/.m2` lock contention. Run `mvn test` in parallel; run Testcontainers (`*IT.java`) and Gate E2E checks **sequentially**.

- **Sequential Gate — Phase 0:** Root `pom.xml` + Core Infra on `.200` + `libs/common-kernel` (`mvn install`).
- **Wave 1A (4 parallel agents):** `discovery-server` + `auth-service` + `catalog-service` + (`cart-service` & `order-service` or split into 4th/5th) + optional `frontend/ecommerce-ui` shell.
- **Wave 1B (4 parallel agents — overlaps Phase 1 finish + Phase 2 start):**
  - `api-gateway` (completes Phase 1 -> run **Gate 1**)
  - `user-service` (Phase 2)
  - `inventory-service` (Phase 2)
  - `storefront-bff` (Phase 2 -> run **Gate 2**)
- **Wave 2 (4 parallel agents — Phase 3 + Phase 4 features):**
  - `payment-service`, `shipping-service`, `notification-service`, `order-service` full Saga wiring (run **Gate 3**) + Angular Storefront/Admin pages.
- **Wave 3 (Phase 5):** `config-server`, Dockerfiles, `docker-compose.apps.yml`, `Jenkinsfile`, Observability profile, k6/JMeter load tests.

---

## 4. Detailed Module Checklist

### Phase 0: Repository, Core Infra & Shared Kernel (`DONE`)
| Item | Path / Host | Status | Notes |
| :--- | :--- | :--- | :--- |
| Root Parent `pom.xml` | `pom.xml` | `DONE` | Java 21, Spring Boot `3.4.5`, Spring Cloud `2024.0.1` |
| Core Infra Compose & SQL | `docker-compose.infra.yml`, `infra/postgres/init-databases.sql` | `DONE` | Deployed to `~/ecommerce-infra` on `192.168.0.200`; all 8 DBs created |
| Shared Kernel | `libs/common-kernel` | `DONE` | `mvn clean install` passed (`9/9` unit tests); auto-config Servlet-guarded |
| **Gate 0** | `mvn install` + healthy infra on `.200` | `PASSED` | `ecom-postgres`, `ecom-redis`, `ecom-kafka` healthy; ports `5432/6379/9092` open |

### Phase 1: Core Slice (First Basic Flow — `DONE`)
| Module | Port | DB | Status | Unit Tests | IT / Gate |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `platform/discovery-server` | `8761` | — | `DONE` | `1/1` | `DONE` |
| `services/auth-service` | `8081` | `auth_db` | `DONE` | `21/21` | `PASSED` |
| `services/catalog-service` (CQRS) | `8083` | `catalog_db` | `DONE` | `32/32` | `PASSED` |
| `services/cart-service` | `8085` | Redis | `DONE` | `28/28` | `PASSED` |
| `services/order-service` (CQRS+Saga base) | `8086` | `order_db` | `DONE` | `28/28` | `PASSED` |
| `platform/api-gateway` | `8080` | Redis | `DONE` | `16/16` | `PASSED` |
| **Gate 1 (Basic Flow E2E)** | `:8080` | — | `PASSED` | — | Register -> Login -> Kafka Profile -> Search -> Cart Merge -> Order (`Idempotency-Key`) -> Logout 401 |

### Phase 2: Module Pack A (Profiles, Inventory Locking & BFF — `DONE`)
| Module | Port | DB | Status | Unit Tests | IT / Gate |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `services/user-service` | `8082` | `user_db` | `DONE` | `22/22` | `PASSED` |
| `services/inventory-service` | `8084` | `inventory_db` | `DONE` | `20/20` | `PASSED` |
| `bff/storefront-bff` | `8091` | None | `DONE` | `17/17` | `PASSED` |
| **Gate 2 (Pack A E2E)** | `:8080` | — | `PASSED` | — | `catalog.product.created` -> Inventory init/adjust + BFF live stock merge |

### Phase 3: Module Pack B (Payments, Shipping, Notifications & Full Saga)
| Module | Port | DB | Status | Unit Tests | IT / Gate |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `services/payment-service` | `8087` | `payment_db` | `NOT_STARTED` | `—` | `—` |
| `services/shipping-service` | `8089` | `shipping_db` | `NOT_STARTED` | `—` | `—` |
| `services/notification-service` | `8088` | `notification_db` | `NOT_STARTED` | `—` | `—` |
| `order-service` Full Saga Compensations | `8086` | `order_db` | `NOT_STARTED` | `—` | `—` |
| **Gate 3 (Full Saga E2E)** | `:8080` | — | `NOT_STARTED` | — | Happy Path + Out-of-Stock + Payment Fail |

### Phase 4 & Phase 5: Frontend & DevOps
| Module | Path | Status | Notes |
| :--- | :--- | :--- | :--- |
| Angular 19 Storefront & Admin UI | `frontend/ecommerce-ui` | `NOT_STARTED` | Note: global Angular CLI is 22.3.0; pin `@angular/cli@19` or confirm version |
| `platform/config-server` | `platform/config-server` (`:8888`) | `NOT_STARTED` | Module Pack C |
| Dockerfiles, `docker-compose.apps.yml`, `Jenkinsfile`, Observability | Root / `infra/` | `NOT_STARTED` | Deploy to `192.168.0.200` |

---

## 5. Key Decisions & Session Log

- **2026-11-29 (Gate 1 & Gate 2 Live E2E Passed):**
  - Drive `F:` freed (`4.83 GB` free); `mvn package -DskipTests -T 1C` packaged all 11 modules cleanly.
  - Fixed 2 live integration bugs caught during E2E: (1) removed manual `this.version = 0L` in `InventoryItem` and `Order` constructors so JPA `isNew()` persists new UUID-keyed entities cleanly (`20/20` + `28/28` tests re-verified); (2) removed `@ConditionalOnBean` from `cart-service` `RedisConfig` and `KafkaConfig` (`28/28` tests re-verified).
  - Live `verify-gates.ps1` passed all 3 batches against `192.168.0.200` (`ecom-postgres`, `ecom-redis`, `ecom-kafka`): JWKS, Register -> Kafka `auth.user.registered` -> `user-service` profile, Address CRUD, Logout Redis blacklist (`401` at Gateway), Admin Catalog CQRS write + `tsvector` search, Kafka `catalog.product.created` -> Inventory init + restock, Storefront BFF live stock merge, Guest-to-User Cart merge, Order creation (`202`) + `Idempotency-Key` replay + CQRS order queries.
- **2026-11-29 (Phase 1 & Phase 2 Code + Unit Tests Completed):**
  - Implemented Wave 1A (`discovery-server`, `auth-service`, `catalog-service`, `cart-service`, `order-service`) and Wave 1B (`api-gateway`, `user-service`, `inventory-service`, `storefront-bff`) in parallel subagent waves.
  - Wired all 11 modules into root `pom.xml`; `mvn test -T 1C` passed (`194/194` unit/WebMvc tests, `BUILD SUCCESS`).
  - `mvn package -DskipTests` failed due to `0 GB` free on `F:` (`20 GB` drive; `73.91 MB` restored after removing partial JARs; `C:` has `215.31 GB` free). Live Gate 1/2 E2E check awaits freeing space on `F:` or redirecting build output.
- **2026-11-29 (Phase 0 Completed):**
  - Created root `pom.xml` (Spring Boot `3.4.5`, Spring Cloud `2024.0.1`, Java 21) and `libs/common-kernel` (`mvn clean install` passed, `9/9` unit tests).
  - Deployed `docker-compose.infra.yml` to `~/ecommerce-infra` on `192.168.0.200`; `ecom-postgres` (8 DBs), `ecom-redis`, and `ecom-kafka` (KRaft) are healthy and reachable from Windows (`1.0 GiB` used / `2.3 GiB` available on VM).
  - Verified local Windows toolchain (Java 21, Maven 3.9.16, Node 26.13.1, Angular CLI 22.3.0) and remote VM `tanvirdev`.
  - Upgraded VM RAM to `3.3 GiB`, removed pre-existing `jenkins` and `biodata-generator-angular` containers, and locked VM static IP to `192.168.0.200/24` via `/etc/netplan/00-installer-config.yaml` (backup at `~/00-installer-config.yaml.bak` on VM).
  - Updated `PROJECT_PLAN.md` to separate `api-gateway` (`:8080`) vs `bff/storefront-bff` (`:8091`), enforce CQRS package layout, and adopt a Core-First 3-container default infra profile.
  - Created `PROGRESS.md` as the persistent cross-chat resume tracker.
