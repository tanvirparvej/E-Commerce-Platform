# Enterprise E-Commerce Platform — Master Architecture & Execution Plan

> **Document Purpose:** Single Source of Truth for architecture, technology contracts, database ownership, CQRS/event flows, CI/CD pipelines, and step-by-step execution phases.
> **Design Goal:** Enable multi-week, production-grade development where **each phase and microservice is modular, isolated, and directly executable by AI coding agents** without architectural drift.

---

## 1. Executive Summary & Architectural Principles

This platform is a **pure microservices, event-driven, CQRS-enabled e-commerce system** built on **Java 21 + Spring Boot 3**, **Angular 19**, **PostgreSQL 16**, **Redis 7**, **Apache Kafka (KRaft)**, and **Jenkins CI/CD**.

### Core Architectural Rules (Non-Negotiable)
1. **Strict Database-per-Service:** Every domain service owns its private PostgreSQL database and Flyway migrations. Cross-service SQL joins or shared tables are strictly forbidden.
2. **Synchronous vs. Asynchronous Communication:**
   - **Sync (REST / OpenFeign or `RestClient`):** Strictly limited to Gateway routing, client-facing queries, and fast pre-checks (e.g., Cart verifying SKU existence). Never chain >2 synchronous calls on a write path.
   - **Async (Kafka Domain Events):** All state transitions across service boundaries (Order -> Inventory -> Payment -> Shipping -> Notification) communicate via Kafka events.
3. **CQRS (Command Query Responsibility Segregation):**
   - **Intra-Service CQRS:** Command handlers (`Write` models, domain invariants, JPA entities) are strictly separated from Query handlers (`Read` DTOs, native/projection queries, Redis-cached views).
   - **Inter-Service CQRS:** Read-heavy views (Catalog search/listing, Order history dashboards) maintain denormalized read projections updated asynchronously via domain events and cached in Redis.
4. **Transactional Outbox Pattern:** Services never dual-write to PostgreSQL and Kafka directly. Events are written to an `outbox_events` table in the same ACID transaction as domain state changes and published reliably to Kafka.
5. **Orchestrated Saga for Distributed Transactions:** Order fulfillment uses an orchestrated Saga in `order-service` with explicit compensating actions on failure (no distributed 2PC locks).
6. **Idempotency & Optimistic Concurrency:** All mutating checkout/payment endpoints enforce `Idempotency-Key` (Redis + DB unique constraint). Stock/ledger updates use `@Version` optimistic locking and Redis distributed locks (`Redisson`) where contention is high.

---

## 2. Pinned Technology Stack

| Layer | Technology | Version / Standard | Purpose |
| :--- | :--- | :--- | :--- |
| **Language & Runtime** | Java LTS | **Java 21** | Virtual threads (`spring.threads.virtual.enabled=true`), records, pattern matching |
| **Backend Framework** | Spring Boot / Spring Cloud | **Spring Boot 3.4.x**, **Spring Cloud 2024.0.x** | Microservices, Gateway, Config, Discovery, Security |
| **Build Tool** | Apache Maven (Wrapper) | **Maven 3.9+** | Multi-module or per-service builds with shared parent BOM |
| **Primary Database** | PostgreSQL | **PostgreSQL 16** | Dedicated DB per service + `tsvector` full-text search |
| **DB Migrations** | Flyway | **Flyway 10+** | Versioned SQL schema migrations (`V1__init.sql`, etc.) |
| **Cache / Locks / Cart** | Redis | **Redis 7.x** (+ Redisson) | Read-through cache, Cart state, Rate limiting, Idempotency, Distributed locks |
| **Event Streaming** | Apache Kafka | **Kafka 3.8+ (KRaft mode)** | Domain events, Saga orchestration, CQRS read-model sync, DLQ |
| **API Docs** | SpringDoc OpenAPI | **OpenAPI 3.1 (Swagger)** | Per-service specs aggregated at API Gateway |
| **Frontend** | Angular | **Angular 19** (Standalone + Signals) | Storefront & Admin Portal, Tailwind CSS / Angular Material |
| **Observability** | Micrometer + OTel + Prometheus + Grafana + Zipkin | OpenTelemetry + Actuator | Distributed tracing, metrics dashboards, structured JSON logs |
| **Testing** | JUnit 5, Mockito, **Testcontainers** | Real Postgres/Redis/Kafka containers | Unit, WebMvc slice, and full integration tests |
| **CI/CD** | Jenkins + Docker + Docker Compose / K8s | Declarative `Jenkinsfile` | Automated build, test, Trivy scan, Docker push, deploy |

---

## 3. High-Level System Architecture

### 3.1 API Gateway vs. BFF (Backend for Frontend)
- **`api-gateway` (`:8080`) — Edge Traffic & Security Gate:** Single public entry point handling CORS, Redis rate limiting, RS256 JWT validation (JWKS), Redis `jti` blacklist checks, `X-Correlation-ID` injection, and aggregated Swagger. **Zero** screen-specific JSON reshaping or business logic.
- **`storefront-bff` (`:8091`) — UI Screen Aggregator (Behind Gateway):** Owns **no database tables**. Sits behind `api-gateway` (`/api/v1/bff/storefront/**`) and uses Java 21 Virtual Threads (`RestClient`) to call 2–4 downstream services in parallel, returning a single tailored payload per Angular screen (e.g., Product Detail = `catalog` + `inventory`; Checkout Summary = `cart` + `user` + `inventory`; Order Tracking = `order` + `payment` + `shipping`). Simple 1:1 endpoints (`/api/v1/auth/**`, `/api/v1/orders/**`) pass straight through the Gateway.

```mermaid
flowchart LR
    Client["Angular 19 UI (Storefront & Admin)"] -->|HTTPS + JWT| GW["API Gateway :8080 (Rate Limit, Auth, Routing)"]

    subgraph Platform["Platform Infrastructure"]
        CFG["Config Server :8888 (Pack C)"]
        DISC["Discovery Server (Eureka) :8761"]
    end

    GW -->|/api/v1/bff/**| BFF["storefront-bff :8091 (Parallel UI Aggregation)"]
    GW --> AUTH["auth-service :8081 [Core]"]
    GW --> CAT["catalog-service :8083 [Core - CQRS + Search]"]
    GW --> CART["cart-service :8085 [Core]"]
    GW --> ORD["order-service :8086 [Core - CQRS + Saga]"]
    GW --> USER["user-service :8082 [Pack A]"]
    GW --> INV["inventory-service :8084 [Pack A]"]
    GW --> PAY["payment-service :8087 [Pack B]"]
    GW --> SHIP["shipping-service :8089 [Pack B]"]

    BFF -->|Parallel Read| CAT
    BFF -->|Parallel Read| INV
    BFF -->|Parallel Read| CART
    BFF -->|Parallel Read| USER
    BFF -->|Parallel Read| ORD

    CAT --> REDIS[("Redis 7 (Cache, Cart, Locks, Rate Limit)")]
    CART --> REDIS
    INV --> REDIS
    ORD --> REDIS
    GW --> REDIS

    AUTH --> PG_AUTH[("auth_db")]
    USER --> PG_USER[("user_db")]
    CAT --> PG_CAT[("catalog_db")]
    INV --> PG_INV[("inventory_db")]
    ORD --> PG_ORD[("order_db")]
    PAY --> PG_PAY[("payment_db")]
    SHIP --> PG_SHIP[("shipping_db")]
    NOTIF["notification-service :8088 [Pack B]"] --> PG_NOTIF[("notification_db")]

    ORD <-->|Saga Commands & Events| KAFKA[["Apache Kafka (KRaft)"]]
    INV <--> KAFKA
    PAY <--> KAFKA
    SHIP <--> KAFKA
    CAT -->|Domain Events| KAFKA
    AUTH -->|UserRegisteredEvent| KAFKA
    KAFKA --> USER
    KAFKA --> NOTIF
```

---

## 4. Target Repository Layout

Organize `F:\E-Commerce-Platform` as a clean monorepo so shared infra, Docker Compose, Jenkins pipelines, and microservices live cohesively while remaining independently buildable (code developed on Windows, containers/infra hosted on Ubuntu VM `tanvirdev` at `192.168.0.200`):

```text
F:\E-Commerce-Platform\
├── PROJECT_PLAN.md                     # Master architecture & execution plan (this file)
├── README.md                           # Quickstart & local run instructions
├── pom.xml                             # Root Maven parent/BOM (versions & compiler plugins)
├── docker-compose.infra.yml            # Core profile: Postgres, Redis, Kafka; Observability profile: Zipkin, Prometheus, Grafana, Mailpit
├── docker-compose.apps.yml             # All Spring Boot services + BFF + Angular Nginx container
├── Jenkinsfile                         # Root monorepo pipeline (affected-service detection + full build)
├── infra/
│   ├── postgres/init-databases.sql     # Creates auth_db, user_db, catalog_db, inventory_db, order_db, payment_db, shipping_db, notification_db
│   ├── prometheus/prometheus.yml       # Scrape configs for all microservices
│   ├── grafana/dashboards/             # Pre-provisioned JVM, Kafka, HTTP dashboards
│   └── jenkins/                        # Jenkins plugins list, JCasC / shared library scripts
├── libs/
│   └── common-kernel/                  # Minimal shared contracts: ApiResponse, ProblemDetail, BaseEvent, CorrelationFilter, Idempotency
├── platform/
│   ├── discovery-server/               # :8761 Eureka Server [Core]
│   ├── config-server/                  # :8888 Spring Cloud Config Server [Pack C]
│   └── api-gateway/                    # :8080 Spring Cloud Gateway (JWT, Redis RateLimiter, OpenAPI aggregator) [Core]
├── bff/
│   └── storefront-bff/                 # :8091 Angular Storefront BFF (Parallel composition via RestClient + Virtual Threads) [Pack A / Core+]
├── services/
│   ├── auth-service/                   # :8081 Identity, RS256 JWT, JWKS, Refresh Tokens [Core]
│   ├── catalog-service/                # :8083 Products, Categories, Variants, CQRS Read View & Search [Core]
│   ├── cart-service/                   # :8085 Redis Shopping Cart & Guest Merge [Core]
│   ├── order-service/                  # :8086 CQRS Order Write/Read + Saga Orchestrator + Outbox [Core]
│   ├── user-service/                   # :8082 Profiles & Addresses [Pack A]
│   ├── inventory-service/              # :8084 Stock, Warehouses, Reservations, Redisson Locks [Pack A]
│   ├── payment-service/                # :8087 Idempotent Payments, Ledger, Refunds [Pack B]
│   ├── notification-service/           # :8088 Kafka Consumer -> Email/In-App + DLQ [Pack B]
│   └── shipping-service/               # :8089 Shipments, Carrier Tracking, Delivery Events [Pack B]
├── frontend/
│   └── ecommerce-ui/                   # Angular 19 Workspace (Storefront + Admin Portal)
└── docs/
    ├── adr/                            # Architecture Decision Records
    └── prompts/                        # Reusable AI-Agent execution prompts per phase/service
```

---

## 5. Cross-Cutting Engineering Standards (AI Agent Guardrails)

Every AI agent implementing any service **must** follow these exact conventions to guarantee seamless integration.

### 5.1 Standard CQRS Package Layout (Per Microservice)
Write models (`command/`) and Read projections (`query/`) never share DTOs, handlers, or repositories. Inside `services/<service-name>/src/main/java/com/ecommerce/<service>/`:
```text
├── <Service>Application.java
├── api/
│   ├── controller/
│   │   ├── <Domain>CommandController.java   # POST/PUT/DELETE (thin; dispatches Commands)
│   │   └── <Domain>QueryController.java     # GET (thin; dispatches Queries)
│   └── dto/                                 # Separate Write Request & Read Projection Response records
├── application/
│   ├── command/                             # CQRS Write Side: Command records + Handlers (@Transactional)
│   ├── query/                               # CQRS Read Side: Query records + Handlers (@Transactional(readOnly = true))
│   ├── projection/                          # Updates Read projections from domain/Kafka events
│   └── saga/                                # (If applicable) Saga state machine / step handlers
├── domain/
│   ├── model/                               # Write Aggregates / Entities / Value Objects / Enums
│   ├── repository/
│   │   ├── <Domain>WriteRepository.java     # JPA repository for normalized write tables
│   │   └── <Domain>ReadRepository.java      # Projection / native tsvector queries on read views
│   └── exception/                           # Domain-specific exceptions mapped to HTTP status
├── infrastructure/
│   ├── cache/                               # Redis cache adapters / Redisson lock helpers
│   ├── messaging/                           # Kafka Producers, Consumers, Outbox Poller, DLQ handlers
│   ├── client/                              # External/internal RestClient or Feign adapters
│   └── config/                              # Security, Redis, Kafka, OpenAPI, VirtualThreads configs
└── src/main/resources/
    ├── application.yml
    └── db/migration/
        ├── V1__write_tables.sql             # Normalized write tables
        ├── V2__read_projections.sql         # Denormalized read views & search indexes
        └── V3__outbox_and_processed.sql     # outbox_events + processed_events tables
```

### 5.2 API & Error Handling Contract
- **URL Prefix:** `/api/v1/<resource>` (Gateway routes `/api/v1/auth/**` -> `auth-service`, etc.).
- **Error Format:** RFC 7807 `ProblemDetail` (`application/problem+json`) with custom properties:
  - `errorCode` (e.g., `INSUFFICIENT_STOCK`, `ORDER_NOT_FOUND`, `DUPLICATE_IDEMPOTENCY_KEY`)
  - `correlationId`
  - `timestamp`
  - `fieldErrors` (for `400 Bad Request` validation errors)
- **Correlation ID:** `X-Correlation-ID` header generated at API Gateway if absent, propagated in MDC logs and Kafka headers.

### 5.3 Security & JWT Propagation Contract
- `auth-service` issues **RS256** signed JWTs (15 min expiry) + opaque Refresh Tokens (7 days, stored hashed in `auth_db` + revocable).
- `auth-service` exposes `GET /.well-known/jwks.json`.
- **API Gateway** and **every downstream microservice** act as OAuth2 Resource Servers validating JWT signatures via JWKS URI (zero DB calls needed for auth verification!).
- JWT Claims: `sub` (UUID userId), `email`, `roles` (`ROLE_CUSTOMER`, `ROLE_ADMIN`, `ROLE_SELLER`), `jti`.
- Revoked `jti` values are checked in Redis (`auth:blacklist:{jti}`) at API Gateway.

### 5.4 Transactional Outbox & Kafka Event Envelope
Every service that emits Kafka events includes an `outbox_events` table:
```sql
CREATE TABLE outbox_events (
    id UUID PRIMARY KEY,
    aggregate_type VARCHAR(100) NOT NULL,
    aggregate_id VARCHAR(100) NOT NULL,
    event_type VARCHAR(150) NOT NULL,
    payload JSONB NOT NULL,
    correlation_id VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    processed_at TIMESTAMPTZ,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' -- PENDING, SENT, FAILED
);
CREATE INDEX idx_outbox_pending ON outbox_events (status, created_at) WHERE status = 'PENDING';
```
**Standard Event Envelope (`BaseEvent<T>`):**
```json
{
  "eventId": "uuid",
  "eventType": "OrderCreatedEvent",
  "eventVersion": 1,
  "occurredAt": "2026-11-28T10:00:00Z",
  "correlationId": "uuid",
  "producer": "order-service",
  "payload": { }
}
```
**Consumer Idempotency:** Every Kafka consumer persists processed `eventId`s in a `processed_events(event_id UUID PRIMARY KEY, processed_at TIMESTAMPTZ)` table (or Redis set for non-critical notifications) to guarantee idempotent handling. Poison messages route to `<topic>.dlq` after 3 exponential backoff retries.

---

## 6. Checkout Saga & CQRS Data Flow (End-to-End Blueprint)

```mermaid
sequenceDiagram
    actor User
    participant GW as API Gateway
    participant ORD as order-service (Saga Orchestrator)
    participant INV as inventory-service
    participant PAY as payment-service
    participant SHIP as shipping-service
    participant NOTIF as notification-service

    User->>GW: POST /api/v1/orders (Idempotency-Key)
    GW->>ORD: Forward + JWT
    ORD->>ORD: Save Order(PENDING) + Outbox(OrderCreatedEvent)
    ORD-->>User: 202 Accepted (orderId, status=PENDING)

    ORD->>INV: Kafka Cmd: inventory.reserve.cmd
    alt Stock Available
        INV->>INV: Lock SKU (Redisson) + Reserve Stock
        INV-->>ORD: Kafka Event: inventory.reserved
        ORD->>ORD: Update Order(INVENTORY_RESERVED)
        ORD->>PAY: Kafka Cmd: payment.authorize.cmd
        alt Payment Succeeded
            PAY-->>ORD: Kafka Event: payment.succeeded
            ORD->>ORD: Update Order(CONFIRMED)
            ORD->>INV: Kafka Cmd: inventory.commit.cmd
            ORD->>SHIP: Kafka Cmd: shipping.create.cmd
            ORD->>NOTIF: Kafka Event: order.confirmed
        else Payment Failed
            PAY-->>ORD: Kafka Event: payment.failed
            ORD->>INV: Kafka Cmd: inventory.release.cmd (Compensate!)
            ORD->>ORD: Update Order(CANCELLED_PAYMENT_FAILED)
            ORD->>NOTIF: Kafka Event: order.cancelled
        end
    else Insufficient Stock
        INV-->>ORD: Kafka Event: inventory.reservation_failed
        ORD->>ORD: Update Order(CANCELLED_OUT_OF_STOCK)
        ORD->>NOTIF: Kafka Event: order.cancelled
    end
```

---

## 7. Detailed Microservice Blueprints (Agent-Ready Specifications)

Each service specification below contains everything an AI agent needs to scaffold, implement, migrate, and test the service independently.

---

### 7.1 `libs/common-kernel` (Shared Library — Not a Runtime Service)
- **Responsibility:** Eliminate boilerplate across services without coupling domain models.
- **Contents:**
  - `ApiResponse<T>` & `PageResponse<T>` wrappers
  - `GlobalExceptionHandler` (`@RestControllerAdvice` producing RFC 7807 `ProblemDetail`)
  - `DomainException` base class + standard HTTP status mapping
  - `BaseEvent<T>` Kafka envelope + `OutboxEvent` entity/repository base helper
  - `CorrelationIdFilter` (Servlet & Reactive) + Feign/RestClient interceptor
  - `SecurityUser` helper (extracts `userId`, `email`, `roles` from `JwtAuthenticationToken`)
- **Done Criteria:** `mvn install` succeeds; unit tests pass for `ProblemDetail` mapping and JWT claim extraction.

---

### 7.2 Platform Services (`config-server`, `discovery-server`, `api-gateway`)

#### A. `discovery-server` (`:8761`)
- **Stack:** `spring-cloud-starter-netflix-eureka-server`
- **Role:** Dynamic service registry. Health-checked via `/actuator/health`.

#### B. `config-server` (`:8888`)
- **Stack:** `spring-cloud-config-server`
- **Role:** Serves centralized base configs (`application.yml` defaults for Zipkin, Prometheus, Eureka URL, Kafka bootstrap) + per-service overrides from `config-repo/`.

#### C. `api-gateway` (`:8080`)
- **Stack:** `spring-cloud-starter-gateway`, `spring-boot-starter-data-redis-reactive`, `spring-boot-starter-oauth2-resource-server`
- **Features:**
  - Route predicates for all `/api/v1/**` and `/api/v1/bff/**` paths via `lb://<service-name>`
  - Redis Token-Bucket `RequestRateLimiter` (KeyResolver by `userId` or client `IP`)
  - JWT signature validation + Redis `auth:blacklist:{jti}` filter
  - Global `CorrelationId` pre/post filter
  - Aggregated Swagger UI (`/swagger-ui.html`) pulling `/v3/api-docs` from downstream services
  - CORS configuration for Angular (`http://localhost:4200` + prod origin)

#### D. `bff/storefront-bff` (`:8091` — Backend for Frontend)
- **Stack:** Spring Boot 3.4 Web (Java 21 Virtual Threads), `RestClient`, `spring-boot-starter-oauth2-resource-server`
- **Role:** Screen-oriented read aggregation & client workflow composer for Angular Storefront (zero database ownership).
- **Endpoints:**
  - `GET /api/v1/bff/storefront/products/{slug}` -> parallel calls to `catalog-service` + `inventory-service`
  - `GET /api/v1/bff/storefront/checkout-summary` -> parallel calls to `cart-service` + `user-service` (addresses) + `inventory-service` (live stock check)
  - `GET /api/v1/bff/storefront/orders/{orderId}` -> parallel calls to `order-service` + `payment-service` + `shipping-service`
  - `GET /api/v1/bff/storefront/home` -> featured categories/products + unread notification count + cart count
- **Resilience:** Circuit breakers/timeouts per downstream call so non-critical panels (e.g., inventory badge or notifications) degrade gracefully without failing the whole page.

---

### 7.3 `auth-service` (`:8081` | DB: `auth_db`)
- **Bounded Context:** Authentication, credentials, token issuance, RBAC roles, JWKS key rotation/exposure.
- **Database Schema (Flyway):**
  - `users_auth(id UUID PK, email UNIQUE, password_hash, status, email_verified, created_at, updated_at)`
  - `roles(id, name UNIQUE)` (`ROLE_CUSTOMER`, `ROLE_ADMIN`, `ROLE_SELLER`)
  - `user_roles(user_id FK, role_id FK)`
  - `refresh_tokens(id UUID PK, user_id FK, token_hash UNIQUE, expires_at, revoked, created_at)`
  - `outbox_events`
- **Redis Keys:**
  - `auth:blacklist:{jti}` (TTL = remaining access token lifetime)
  - `auth:login_attempts:{email}` (Brute-force protection, TTL 15m)
- **REST Endpoints:**
  - `POST /api/v1/auth/register` -> creates user + emits `UserRegisteredEvent`
  - `POST /api/v1/auth/login` -> returns `{ accessToken, refreshToken, expiresIn }`
  - `POST /api/v1/auth/refresh` -> rotates refresh token
  - `POST /api/v1/auth/logout` -> revokes refresh token + blacklists current `jti` in Redis
  - `GET /.well-known/jwks.json` -> public RSA key set
- **Kafka Produced:** `auth.user.registered` (`UserRegisteredEvent`)
- **Done Criteria:** Register/login/refresh/logout + JWKS verified via Testcontainers (Postgres + Redis + Kafka).

---

### 7.4 `user-service` (`:8082` | DB: `user_db`)
- **Bounded Context:** Customer profile details, shipping/billing address book, preferences.
- **Database Schema:**
  - `user_profiles(user_id UUID PK, email, first_name, last_name, phone, avatar_url, created_at, updated_at)`
  - `addresses(id UUID PK, user_id FK, label, recipient_name, line1, line2, city, state, postal_code, country, is_default, created_at)`
  - `processed_events`
- **Kafka Consumed:** `auth.user.registered` -> auto-provisions `user_profiles` row idempotently.
- **REST Endpoints:**
  - `GET /api/v1/users/me`, `PUT /api/v1/users/me`
  - `GET /api/v1/users/me/addresses`, `POST /api/v1/users/me/addresses`, `PUT /api/v1/users/me/addresses/{id}`, `DELETE /api/v1/users/me/addresses/{id}`
  - `GET /api/v1/internal/users/{userId}/addresses/{addressId}` (for snapshot validation if needed)
- **Done Criteria:** Auto-profile creation on Kafka event + full CRUD for addresses with ownership checks.

---

### 7.5 `catalog-service` (`:8083` | DB: `catalog_db` — **Full CQRS**)
- **Bounded Context:** Categories, Brands, Products, SKUs/Variants, Pricing, Attributes, Search & Read Projections.
- **CQRS Split:**
  - **Write Side (Normalized):** `categories`, `brands`, `products`, `product_variants(id, product_id, sku UNIQUE, price_cents, currency, attributes JSONB, status)`, `product_images`, `outbox_events`.
  - **Read Side (Denormalized Projection + Search):** `product_read_view(product_id PK, slug, name, category_path, brand_name, min_price_cents, max_price_cents, primary_image, in_stock, attributes_json JSONB, search_vector TSVECTOR)`. Updated synchronously or via internal domain listener / Kafka projection + cached in Redis.
- **Redis Keys:**
  - `catalog:product:{slugOrId}` (JSON DTO, TTL 30m, evicted on update/stock change)
  - `catalog:categories:tree` (TTL 2h)
- **REST Endpoints:**
  - **Commands (Admin):** `POST/PUT/DELETE /api/v1/admin/categories`, `POST/PUT/DELETE /api/v1/admin/products`, `POST/PUT /api/v1/admin/products/{id}/variants`
  - **Queries (Public):**
    - `GET /api/v1/catalog/products?q=&category=&brand=&minPrice=&maxPrice=&sort=&page=&size=` (Full-text `tsvector` + indexed filtering)
    - `GET /api/v1/catalog/products/{slug}` (Redis cache-aside)
    - `GET /api/v1/catalog/categories/tree`
    - `POST /api/v1/catalog/skus/batch` (Bulk SKU price/title lookup for Cart & Order snapshot)
- **Kafka Produced:** `catalog.product.created`, `catalog.product.updated`, `catalog.sku.price-changed`
- **Kafka Consumed:** `inventory.stock.changed` (updates `in_stock` flag on `product_read_view` + evicts Redis product cache!)
- **Done Criteria:** Full CQRS package separation, Postgres `tsvector` search tests, Redis cache hit/eviction integration tests.

---

### 7.6 `inventory-service` (`:8084` | DB: `inventory_db`)
- **Bounded Context:** Stock quantities (`available_qty`, `reserved_qty`), multi-warehouse support, time-bound reservations, Saga stock locking.
- **Database Schema:**
  - `inventory_items(id UUID PK, sku UNIQUE, warehouse_code, available_qty INT >= 0, reserved_qty INT >= 0, version BIGINT)`
  - `stock_reservations(id UUID PK, order_id UUID, sku, quantity INT, status VARCHAR(20) [RESERVED, COMMITTED, RELEASED, EXPIRED], expires_at TIMESTAMPTZ, UNIQUE(order_id, sku))`
  - `stock_ledger(id UUID PK, sku, delta, reason, reference_id, created_at)`
  - `outbox_events`, `processed_events`
- **Concurrency & Redis:**
  - Redisson lock `lock:inventory:sku:{sku}` around reservation mutations + DB `@Version` optimistic locking.
  - Scheduled sweeper releases expired `RESERVED` records after 15 minutes if Saga stalls.
- **Kafka Consumed:**
  - `catalog.product.created` -> initializes `inventory_items` with 0 qty
  - `inventory.reserve.cmd` -> reserves all SKUs atomically for `orderId`; emits `inventory.reserved` or `inventory.reservation_failed`
  - `inventory.commit.cmd` -> deducts `reserved_qty` permanently (`COMMITTED`)
  - `inventory.release.cmd` -> moves `reserved_qty` back to `available_qty` (`RELEASED`)
- **Kafka Produced:** `inventory.reserved`, `inventory.reservation_failed`, `inventory.stock.changed`
- **REST Endpoints:**
  - `GET /api/v1/inventory/skus/{sku}` (public/internal availability)
  - `POST /api/v1/admin/inventory/adjust` (Admin stock restock/adjustment)
- **Done Criteria:** Concurrent reservation stress test (multiple threads trying to buy last item -> exactly 1 succeeds, others fail cleanly).

---

### 7.7 `cart-service` (`:8085` | Primary: Redis + Optional `cart_db` audit)
- **Bounded Context:** Fast shopping cart operations for guests & authenticated users, cart merge on login.
- **Storage Design (Redis):**
  - `cart:user:{userId}` (Redis Hash or JSON string, TTL 30 days)
  - `cart:guest:{guestToken}` (Redis Hash/JSON, TTL 7 days)
  - Item structure: `{ sku, productId, productName, unitPriceCents, quantity, imageUrl, addedAt }`
- **Sync Integration:** Calls `catalog-service` (`/api/v1/catalog/skus/batch`) & `inventory-service` when adding/validating cart items so prices/availability are accurate before checkout.
- **REST Endpoints:**
  - `GET /api/v1/cart` (resolves via JWT `userId` or `X-Guest-Token` header)
  - `POST /api/v1/cart/items` (`{ sku, quantity }`)
  - `PUT /api/v1/cart/items/{sku}`
  - `DELETE /api/v1/cart/items/{sku}`
  - `DELETE /api/v1/cart`
  - `POST /api/v1/cart/merge` (merges `X-Guest-Token` cart into authenticated user cart on login)
- **Kafka Consumed:** `order.confirmed` -> clears user's cart automatically.
- **Done Criteria:** Guest cart, user cart, merge logic, and auto-clear on `order.confirmed` tested with Testcontainers Redis + Kafka.

---

### 7.8 `order-service` (`:8086` | DB: `order_db` — **CQRS + Saga Orchestrator**)
- **Bounded Context:** Order creation, pricing snapshot, Saga state machine orchestration, order history read views, cancellations.
- **Database Schema:**
  - **Write Tables:**
    - `orders(id UUID PK, order_number UNIQUE, user_id, status, subtotal_cents, tax_cents, shipping_cents, discount_cents, total_cents, currency, shipping_address_json JSONB, idempotency_key UNIQUE, failure_reason, version BIGINT, created_at, updated_at)`
    - `order_items(id UUID PK, order_id FK, sku, product_name, unit_price_cents, quantity, line_total_cents)`
    - `order_saga_state(order_id PK, current_step, payload JSONB, updated_at)`
    - `outbox_events`, `processed_events`
  - **CQRS Read Table:**
    - `order_summary_view(order_id PK, order_number, user_id, status, item_count, total_cents, primary_item_name, primary_item_image, tracking_number, created_at)` (Indexed by `(user_id, created_at DESC)` and `(status, created_at DESC)`).
- **Redis Keys:**
  - `order:idempotency:{userId}:{key}` (caches 202 response for 24h)
- **REST Endpoints:**
  - **Commands:**
    - `POST /api/v1/orders` (Requires `Idempotency-Key`; validates SKUs/prices from `catalog-service`, creates `PENDING` order, kicks off Saga)
    - `POST /api/v1/orders/{orderId}/cancel` (Allows cancellation if not yet `SHIPPED`; triggers compensating release/refund commands)
  - **Queries:**
    - `GET /api/v1/orders` (User's paginated orders from `order_summary_view`)
    - `GET /api/v1/orders/{orderId}` (Full detail)
    - `GET /api/v1/admin/orders?status=&from=&to=` (Admin order dashboard)
- **Saga Flow:** Orchestrates `inventory.reserve.cmd` -> `payment.authorize.cmd` -> `inventory.commit.cmd` + `shipping.create.cmd` -> `order.confirmed`, plus full compensations (`inventory.release.cmd`, `payment.refund.cmd`).
- **Done Criteria:** Full happy-path Saga + out-of-stock compensation + payment-failure compensation verified end-to-end with Testcontainers Kafka + Postgres.

---

### 7.9 `payment-service` (`:8087` | DB: `payment_db`)
- **Bounded Context:** Payment intents, payment gateway abstraction (Mock + Stripe-ready interface), double-entry ledger, idempotent refunds.
- **Database Schema:**
  - `payments(id UUID PK, order_id UNIQUE, user_id, amount_cents, currency, provider, provider_tx_id, status [PENDING, SUCCEEDED, FAILED, REFUNDED], idempotency_key UNIQUE, failure_reason, created_at, updated_at)`
  - `payment_ledger(id UUID PK, payment_id FK, entry_type [DEBIT, CREDIT, REFUND], amount_cents, created_at)`
  - `outbox_events`, `processed_events`
- **Design Pattern:** `PaymentGatewayAdapter` interface with `MockPaymentGatewayAdapter` (supports deterministic test rules, e.g., amount ending in `99` or test card token triggers decline) and `StripePaymentGatewayAdapter` toggleable via Spring profile.
- **Kafka Consumed:** `payment.authorize.cmd`, `payment.refund.cmd`
- **Kafka Produced:** `payment.succeeded`, `payment.failed`, `payment.refunded`
- **REST Endpoints:**
  - `GET /api/v1/payments/orders/{orderId}`
  - `POST /api/v1/payments/webhooks/{provider}` (HMAC signature verification)
- **Done Criteria:** Idempotent charge/refund + webhook validation + ledger consistency tests.

---

### 7.10 `shipping-service` (`:8089` | DB: `shipping_db`)
- **Bounded Context:** Shipment fulfillment, tracking numbers, carrier status lifecycle.
- **Database Schema:**
  - `shipments(id UUID PK, order_id UNIQUE, user_id, carrier, tracking_number UNIQUE, status [LABEL_CREATED, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERED], address_json JSONB, shipped_at, delivered_at)`
  - `shipment_events(id UUID PK, shipment_id FK, status, location, description, occurred_at)`
  - `outbox_events`, `processed_events`
- **Kafka Consumed:** `shipping.create.cmd`
- **Kafka Produced:** `shipping.created`, `shipping.dispatched`, `shipping.delivered` (consumed by `order-service` to update Order status & `order_summary_view`, and by `notification-service`).
- **REST Endpoints:**
  - `GET /api/v1/shipments/orders/{orderId}`
  - `PATCH /api/v1/admin/shipments/{shipmentId}/status` (Admin / carrier simulator advances shipment status)

---

### 7.11 `notification-service` (`:8088` | DB: `notification_db`)
- **Bounded Context:** Multi-channel notifications (Email via SMTP/Mailpit, In-App notification feed).
- **Database Schema:**
  - `notifications(id UUID PK, user_id, channel [EMAIL, IN_APP], template_code, subject, body, status [SENT, FAILED], read_at, created_at)`
  - `processed_events`
- **Kafka Consumed:** `auth.user.registered`, `order.confirmed`, `order.cancelled`, `payment.failed`, `shipping.dispatched`, `shipping.delivered`
- **REST Endpoints:**
  - `GET /api/v1/notifications/me`, `PATCH /api/v1/notifications/{id}/read`
- **Resilience:** Retry x3 with backoff -> routes permanently failed messages to `notification.dlq`.

---

## 8. Angular 19 Frontend Architecture (`frontend/ecommerce-ui`)

- **Architecture:** Feature-sliced Standalone Components + **Angular Signals** (lightweight reactive state stores per feature) + Functional HTTP Interceptors (`authInterceptor` for JWT + auto-refresh queue, `correlationInterceptor`, `errorToastInterceptor`).
- **Styling:** Tailwind CSS + Angular Material (or PrimeNG) with responsive mobile-first storefront layout.
- **Modules / Lazy Routes:**
  1. **Core & Layout:** Navbar (live cart badge, search bar, user menu), Footer, Toast notifications.
  2. **Auth Feature (`/auth/*`):** Login, Register, Token Refresh, Guest-Cart Auto-Merge on Login.
  3. **Storefront Feature (`/`, `/products`, `/products/:slug`):** Category navigation, faceted search filters (debounced Signal query), variant selector, real-time stock badge.
  4. **Cart & Checkout (`/cart`, `/checkout`):** Slide-over cart drawer, address picker, simulated payment step, `Idempotency-Key` generation per checkout attempt, live Order status polling/updates (`/orders/:id`).
  5. **Customer Account (`/account/*`):** Profile, Address Book, Order History, In-App Notifications.
  6. **Admin Portal (`/admin/*`, guarded by `adminRoleGuard`):** Product/Variant CRUD, Inventory restock console, Order & Shipment management, Embedded Grafana/Metrics links.

---

## 9. Jenkins CI/CD & DevOps Plan

### 9.1 Remote VM Infrastructure (`docker-compose.infra.yml` on `tanvirdev` `192.168.0.200`, 4 GB RAM)
- **Default Core Profile (3 lightweight containers for Core Basic Flow):**
  - **PostgreSQL 16** (single container running `init-databases.sql` for 8 isolated logical databases)
  - **Redis 7**
  - **Apache Kafka 3.8 (KRaft)**
- **Optional `--profile tools` / `--profile observability` (enabled in Module Pack C or when needed):**
  - Kafka UI (`:8090`), Mailpit (`:8025` UI / `:1025` SMTP)
  - Zipkin (`:9411`), Prometheus (`:9090`), Grafana (`:3000`), Jenkins LTS (`:8088` / `:8095`)

### 9.2 Jenkins Pipeline Architecture (`Jenkinsfile`)
Declarative multi-stage pipeline with **affected-service detection** (`git diff` changeset analysis) so PRs only rebuild/test modified services while `main` runs full integration checks:
1. **Stage 1 — Checkout & Change Detection:** Identify changed modules (`common-kernel`, `services/*`, `bff/*`, `frontend`).
2. **Stage 2 — Build & Code Quality:** `mvn clean verify -DskipITs` (Unit tests + Checkstyle/Spotless formatting) and `ng lint && ng test` for Angular.
3. **Stage 3 — Integration Tests (Testcontainers):** Run `*IT.java` against real ephemeral Postgres, Redis, and Kafka containers.
4. **Stage 4 — Package & Docker Image Build:** Multi-stage `Dockerfile` (Eclipse Temurin 21 JRE Alpine, non-root user) + Angular Nginx build.
5. **Stage 5 — Security Scan:** Trivy vulnerability scan on built images (`HIGH`/`CRITICAL` gate).
6. **Stage 6 — Push & Deploy:** Push tagged images (`<git-sha>`, `latest`) -> Deploy via `docker compose -f docker-compose.apps.yml up -d` (Staging) / Helm upgrade (Production).

---

## 10. Modular Core-First Execution Roadmap & Parallel Multi-Agent Waves

Instead of building every service up front, we start with a **6-Service Core Slice (First Basic Flow)** + **3 Core Infra Containers**, then plug in additional module packs without rewriting existing services.

```text
Phase 0 (MUST COMPLETE FIRST: Parent POM + common-kernel + Core Infra)
   │
   ├──► Wave 1A [Parallel]: discovery-server + auth-service + catalog-service + cart-service + order-service
   ├──► Wave 1B [Parallel]: frontend/ecommerce-ui (Angular 19 shell + auth + catalog + cart + order pages)
   │       │
   │       ▼ (after auth-service & discovery-server contracts exist)
   └──► Wave 1C: api-gateway ──► Gate 1: FIRST BASIC FLOW WORKS END-TO-END
           │
           ├──► Module Pack A [Parallel]: user-service + inventory-service + storefront-bff
           ├──► Module Pack B [Parallel]: payment-service + shipping-service + notification-service
           └──► Module Pack C [Parallel]: config-server + observability + Jenkinsfile + Dockerfiles
```

### Phase 0: Repository, Core Infra & Shared Kernel (Sequential Gate)
- [x] Initialize root Maven parent `pom.xml` (Java 21, Spring Boot 3.4.x, Spring Cloud 2024.0.x, Testcontainers BOM).
- [x] Create `docker-compose.infra.yml` (Core: Postgres, Redis, Kafka KRaft; Profiles: Observability & Jenkins) + `infra/postgres/init-databases.sql`.
- [x] Deploy & verify Core Infra containers on Ubuntu VM `192.168.0.200`.
- [x] Build & install `libs/common-kernel` (`ApiResponse`, `ProblemDetail` handler, `BaseEvent`, `CorrelationIdFilter`, `Outbox` base, `SecurityUser`).
- **Gate 0:** `mvn clean install` on `libs/common-kernel` passes; Postgres, Redis, and Kafka are healthy on `192.168.0.200`. (`PASSED`)

### Phase 1 (Core Slice — First Basic Flow: Register -> Browse -> Cart -> Order)
*(Can run in parallel via subagents once Gate 0 passes)*
- [x] **Agent 1A:** `platform/discovery-server` (`:8761`)
- [x] **Agent 1B:** `services/auth-service` (`:8081`) — Register, Login, RS256 JWT, JWKS, Refresh Token, Redis Blacklist, `UserRegisteredEvent` outbox
- [x] **Agent 1C:** `services/catalog-service` (`:8083`) — CQRS Write/Read (`product_read_view` + Postgres `tsvector` search + Redis cache-aside)
- [x] **Agent 1D:** `services/cart-service` (`:8085`) — Redis guest & user cart, SKU validation via `catalog-service`, guest-to-user merge
- [x] **Agent 1E:** `services/order-service` (`:8086`) — CQRS Order Write/Read, `Idempotency-Key`, Outbox (`OrderCreatedEvent`), Saga state machine base
- [x] **Agent 1F (Wave 1C):** `platform/api-gateway` (`:8080`) — Routes, JWKS JWT validation, Redis rate limiting, `jti` blacklist filter, Swagger aggregation
- **Gate 1 (Basic Flow):** Through `api-gateway`: Register -> Login -> Create & Search Products (CQRS) -> Add to Cart -> Place Order -> View Order History. (`PASSED`)

### Phase 2 (Module Pack A — Profiles, Real Inventory Locking & BFF)
*(All 3 services can run in parallel via subagents)*
- [x] **Agent 2A:** `services/user-service` (`:8082`) — Consumes `auth.user.registered`, Profile & Address CRUD
- [x] **Agent 2B:** `services/inventory-service` (`:8084`) — Stock management, Redisson locks, `@Version` optimistic locking, reservation TTL sweeper, Kafka consumer for `catalog.product.created` & `inventory.*.cmd`
- [x] **Agent 2C:** `bff/storefront-bff` (`:8091`) — Parallel aggregation (`RestClient` + Virtual Threads) for Product Detail, Checkout Summary, Order Detail; add `/api/v1/bff/**` route in `api-gateway`
- **Gate 2:** Product Detail BFF combines catalog + live stock; Order reserves real inventory with concurrent thread test passing. (`PASSED`)

### Phase 3 (Module Pack B — Payments, Shipping, Notifications & Full Saga)
*(All 3 new services + `order-service` Saga wiring can run in parallel)*
- [ ] **Agent 3A:** `services/payment-service` (`:8087`) — `PaymentGatewayAdapter` (Mock + Stripe-ready), double-entry ledger, idempotent Kafka authorize/refund handlers
- [ ] **Agent 3B:** `services/shipping-service` (`:8089`) — Shipment creation on `shipping.create.cmd`, carrier status updates -> `order-service`
- [ ] **Agent 3C:** `services/notification-service` (`:8088`) — Consumes domain events, sends HTML emails to Mailpit, stores in-app notifications, DLQ handling
- [ ] **Agent 3D:** Wire full Saga orchestration & compensations in `order-service` (`inventory.reserve.cmd` -> `payment.authorize.cmd` -> `inventory.commit.cmd` + `shipping.create.cmd`, plus `inventory.release.cmd` / `payment.refund.cmd`)
- **Gate 3:** Execute 3 full Saga tests: (1) Happy Path; (2) Out-of-Stock Failure; (3) Payment Declined -> Inventory Compensating Release verified.

### Phase 4 (Frontend — Angular 19 Storefront & Admin Portal)
*(Can overlap with Phases 1–3 once DTO/OpenAPI contracts are defined)*
- [ ] **Agent 4A:** Bootstrap Angular 19 app (`frontend/ecommerce-ui`), Tailwind/Material, Auth interceptors, Signal stores, Layout
- [ ] **Agent 4B:** Storefront pages consuming `/api/v1/bff/storefront/**` & `/api/v1/**`
- [ ] **Agent 4C:** Admin Portal (Product/Variant manager, Inventory adjustment, Order & Shipment dashboard)
- **Gate 4:** Complete browser E2E user journey: Browse -> Add to Cart -> Register/Login (Cart merges) -> Checkout -> Track Order -> Admin marks Delivered.

### Phase 5 (Module Pack C — Config Server, CI/CD, Observability & Hardening)
- [ ] Add `platform/config-server` (`:8888`), multi-stage `Dockerfile`s for every service/BFF/UI, and `docker-compose.apps.yml`.
- [ ] Configure `Jenkinsfile`, Testcontainers CI execution, Trivy image scan.
- [ ] Enable `observability` profile (Zipkin, Prometheus, Grafana dashboards) + k6/JMeter load test.
- **Gate 5:** Push a commit -> Jenkins builds, runs unit + Testcontainers ITs, scans images, deploys full stack cleanly to `tanvirdev`.

---

## 11. AI-Agent Execution Playbook (Multi-Agent Rules)

When executing any task in this plan, each AI agent (or subagent) receives a bounded prompt referencing this file:
1. **Read `PROJECT_PLAN.md`** (Section 5 CQRS Standards + target service's Section 7 Blueprint).
2. **Scope strictly** to the assigned module/service (`services/<name>` or `bff/<name>`)—never modify unrelated services or bypass `common-kernel` contracts. (Use isolated git worktrees/`share` workspaces when multiple subagents edit in parallel.)
3. **Implement in order:**
   - Maven `pom.xml` + `application.yml`
   - Flyway SQL migrations (`V1__write_tables.sql`, `V2__read_projections.sql`, `V3__outbox_and_processed.sql`)
   - Domain entities + `Write`/`Read` repositories
   - CQRS Commands/Queries/Projections + Kafka/Redis infrastructure
   - Thin Command/Query REST Controllers + OpenAPI annotations
   - Unit Tests + Testcontainers Integration Tests (`*IT.java`)
4. **Verify before reporting done:** Run `mvn test` / `mvn verify` for that module and report exact pass/fail output.

---

## 12. Progress Tracker

> Live module-by-module status, environment snapshot, and cross-session resume instructions are maintained in [`PROGRESS.md`](./PROGRESS.md).

| Phase | Scope | Status |
| :--- | :--- | :--- |
| **Phase 0** | Repo setup, `docker-compose.infra.yml` on `192.168.0.200`, `libs/common-kernel` | `DONE` |
| **Phase 1 (Core)** | `discovery-server`, `auth-service`, `catalog-service`, `cart-service`, `order-service`, `api-gateway` | `DONE` |
| **Phase 2 (Pack A)** | `user-service`, `inventory-service`, `storefront-bff` | `DONE` |
| **Phase 3 (Pack B)** | `payment-service`, `shipping-service`, `notification-service`, full Saga compensations | `NOT_STARTED` |
| **Phase 4 (UI)** | Angular 19 Storefront & Admin Portal | `NOT_STARTED` |
| **Phase 5 (Pack C)** | `config-server`, Jenkins CI/CD, Docker Compose full stack, Grafana/Zipkin, Load testing | `NOT_STARTED` |
