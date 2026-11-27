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

```mermaid
flowchart LR
    Client["Angular 19 UI (Storefront & Admin)"] -->|HTTPS + JWT| GW["API Gateway :8080 (Rate Limit, Auth, Routing)"]

    subgraph Platform["Platform Infrastructure"]
        CFG["Config Server :8888"]
        DISC["Discovery Server (Eureka) :8761"]
    end

    GW --> AUTH["auth-service :8081"]
    GW --> USER["user-service :8082"]
    GW --> CAT["catalog-service :8083 (CQRS + Search)"]
    GW --> INV["inventory-service :8084"]
    GW --> CART["cart-service :8085"]
    GW --> ORD["order-service :8086 (CQRS + Saga)"]
    GW --> PAY["payment-service :8087"]
    GW --> SHIP["shipping-service :8089"]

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
    NOTIF["notification-service :8088"] --> PG_NOTIF[("notification_db")]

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

Organize `F:\E-Commerce-Platform` as a clean monorepo so shared infra, Docker Compose, Jenkins pipelines, and microservices live cohesively while remaining independently buildable:

```text
F:\E-Commerce-Platform\
├── PROJECT_PLAN.md                     # Master architecture & execution plan (this file)
├── README.md                           # Quickstart & local run instructions
├── pom.xml                             # Root Maven parent/BOM (versions & compiler plugins)
├── docker-compose.infra.yml            # Postgres (multi-db), Redis, Kafka KRaft, Zipkin, Prometheus, Grafana, Mailpit, Jenkins
├── docker-compose.apps.yml             # All Spring Boot services + Angular Nginx container
├── Jenkinsfile                         # Root monorepo pipeline (affected-service detection + full build)
├── infra/
│   ├── postgres/init-databases.sql     # Creates auth_db, user_db, catalog_db, inventory_db, order_db, payment_db, shipping_db, notification_db
│   ├── prometheus/prometheus.yml       # Scrape configs for all microservices
│   ├── grafana/dashboards/             # Pre-provisioned JVM, Kafka, HTTP dashboards
│   └── jenkins/                        # Jenkins plugins list, JCasC / shared library scripts
├── libs/
│   └── common-kernel/                  # Minimal shared contracts: ApiResponse, ProblemDetail, BaseEvent, CorrelationFilter, Idempotency
├── platform/
│   ├── config-server/                  # :8888 Spring Cloud Config Server + native/git config repo
│   ├── discovery-server/               # :8761 Eureka Server
│   └── api-gateway/                    # :8080 Spring Cloud Gateway (JWT, Redis RateLimiter, OpenAPI aggregator)
├── services/
│   ├── auth-service/                   # :8081 Identity, RS256 JWT, JWKS, Refresh Tokens
│   ├── user-service/                   # :8082 Profiles & Addresses
│   ├── catalog-service/                # :8083 Products, Categories, Variants, CQRS Read View & Search
│   ├── inventory-service/              # :8084 Stock, Warehouses, Reservations, Redisson Locks
│   ├── cart-service/                   # :8085 Redis Shopping Cart & Guest Merge
│   ├── order-service/                  # :8086 CQRS Order Write/Read + Saga Orchestrator + Outbox
│   ├── payment-service/                # :8087 Idempotent Payments, Ledger, Refunds
│   ├── notification-service/           # :8088 Kafka Consumer -> Email/In-App + DLQ
│   └── shipping-service/               # :8089 Shipments, Carrier Tracking, Delivery Events
├── frontend/
│   └── ecommerce-ui/                   # Angular 19 Workspace (Storefront + Admin Portal)
└── docs/
    ├── adr/                            # Architecture Decision Records
    └── prompts/                        # Reusable AI-Agent execution prompts per phase/service
```

---

## 5. Cross-Cutting Engineering Standards (AI Agent Guardrails)

Every AI agent implementing any service **must** follow these exact conventions to guarantee seamless integration.

### 5.1 Standard Package Layout (Per Microservice)
Inside `services/<service-name>/src/main/java/com/ecommerce/<service>/`:
```text
├── <Service>Application.java
├── config/                  # Security, Redis, Kafka, OpenAPI, VirtualThreads configs
├── api/
│   ├── controller/          # REST controllers (thin! delegates to CommandBus / QueryService)
│   └── dto/                 # Request/Response Java records with Jakarta Validation
├── application/
│   ├── command/             # CQRS Write Side: Command records + CommandHandlers (@Transactional)
│   ├── query/               # CQRS Read Side: Query records + QueryHandlers (@Transactional(readOnly = true))
│   └── saga/                # (If applicable) Saga state machine / step handlers
├── domain/
│   ├── model/               # JPA Entities / Aggregates / Value Objects / Enums
│   ├── repository/          # Write & Read Spring Data repositories
│   └── exception/           # Domain-specific exceptions mapped to HTTP status
├── infrastructure/
│   ├── cache/               # Redis cache adapters / Redisson lock helpers
│   ├── messaging/           # Kafka Producers, Consumers, Outbox Poller, DLQ handlers
│   └── client/              # External/internal RestClient or Feign adapters
└── src/main/resources/
    ├── application.yml
    └── db/migration/        # Flyway: V1__init_schema.sql, V2__outbox_table.sql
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
  - Route predicates for all `/api/v1/**` paths via `lb://<service-name>`
  - Redis Token-Bucket `RequestRateLimiter` (KeyResolver by `userId` or client `IP`)
  - JWT signature validation + Redis `auth:blacklist:{jti}` filter
  - Global `CorrelationId` pre/post filter
  - Aggregated Swagger UI (`/swagger-ui.html`) pulling `/v3/api-docs` from downstream services
  - CORS configuration for Angular (`http://localhost:4200` + prod origin)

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

### 9.1 Local Infrastructure (`docker-compose.infra.yml`)
- **PostgreSQL 16** (single container in dev running `init-databases.sql` for 8 isolated logical databases; separate RDS/instances in production)
- **Redis 7** + RedisInsight
- **Apache Kafka 3.8 (KRaft)** + Kafka UI (`:8090`)
- **Mailpit** (`:8025` UI / `:1025` SMTP) for email verification in dev
- **Observability:** Zipkin (`:9411`), Prometheus (`:9090`), Grafana (`:3000`)
- **Jenkins LTS** (`:8088` or `:8095`) with Docker socket mount & Maven/Node/JDK 21 agents

### 9.2 Jenkins Pipeline Architecture (`Jenkinsfile`)
Declarative multi-stage pipeline with **affected-service detection** (`git diff` changeset analysis) so PRs only rebuild/test modified services while `main` runs full integration checks:
1. **Stage 1 — Checkout & Change Detection:** Identify changed modules (`common-kernel`, `services/*`, `frontend`).
2. **Stage 2 — Build & Code Quality:** `mvn clean verify -DskipITs` (Unit tests + Checkstyle/Spotless formatting) and `ng lint && ng test` for Angular.
3. **Stage 3 — Integration Tests (Testcontainers):** Run `*IT.java` against real ephemeral Postgres, Redis, and Kafka containers.
4. **Stage 4 — Package & Docker Image Build:** Multi-stage `Dockerfile` (Eclipse Temurin 21 JRE Alpine, non-root user) + Angular Nginx build.
5. **Stage 5 — Security Scan:** Trivy vulnerability scan on built images (`HIGH`/`CRITICAL` gate).
6. **Stage 6 — Push & Deploy:** Push tagged images (`<git-sha>`, `latest`) -> Deploy via `docker compose -f docker-compose.apps.yml up -d` (Staging) / Helm upgrade (Production).

---

## 10. Step-by-Step Execution Roadmap (Multi-Week Plan)

Each phase has explicit **deliverables**, **AI Agent execution units**, and a **Verification Gate** that must pass before starting the next phase.

### Phase 0: Repository, Infrastructure & Shared Kernel (Week 1 — Days 1-3)
- [ ] Initialize root Maven parent `pom.xml` (Java 21, Spring Boot 3.4.x, Spring Cloud 2024.0.x, Testcontainers BOM).
- [ ] Create `docker-compose.infra.yml` + `infra/postgres/init-databases.sql` + Prometheus/Grafana configs.
- [ ] Verify all infra containers boot cleanly (`Postgres`, `Redis`, `Kafka`, `Zipkin`, `Prometheus`, `Grafana`, `Mailpit`).
- [ ] Build `libs/common-kernel` (`ApiResponse`, `ProblemDetail` handler, `BaseEvent`, `CorrelationIdFilter`, `Outbox` base).
- **Gate 0:** `mvn clean install` on `libs/common-kernel` passes; `docker compose -f docker-compose.infra.yml up -d` healthy.

### Phase 1: Platform Backbone & Security Foundation (Week 1 — Days 4-7)
- [ ] **Agent Task 1A:** Build `discovery-server` (`:8761`) & `config-server` (`:8888`) with Dockerfiles.
- [ ] **Agent Task 1B:** Build `auth-service` (`:8081`) — Register, Login, RS256 JWT, JWKS, Refresh Token, Redis Blacklist, `UserRegisteredEvent` outbox.
- [ ] **Agent Task 1C:** Build `api-gateway` (`:8080`) — Routes, JWKS JWT validation, Redis rate limiting, Redis `jti` blacklist filter, Swagger aggregation.
- [ ] **Agent Task 1D:** Build `user-service` (`:8082`) — Consumes `auth.user.registered`, Profile & Address CRUD.
- **Gate 1:** End-to-end Postman/curl flow through `api-gateway`: Register -> Kafka event -> `user-service` auto-creates profile -> Login -> Access `/api/v1/users/me` -> Logout -> Token rejected by Gateway.

### Phase 2: Product Catalog (CQRS), Inventory & Cart (Week 2)
- [ ] **Agent Task 2A:** Build `catalog-service` (`:8083`) — Write commands (Categories/Products/Variants), CQRS `product_read_view` + Postgres `tsvector` search + Redis cache-aside.
- [ ] **Agent Task 2B:** Build `inventory-service` (`:8084`) — Stock management, Redisson locks, `@Version` optimistic locking, reservation TTL sweeper, Kafka consumer for `catalog.product.created`.
- [ ] **Agent Task 2C:** Build `cart-service` (`:8085`) — Redis guest & user cart, SKU validation via `catalog-service`, guest-to-user merge.
- **Gate 2:** Create products via Admin API -> stock initialized in `inventory-service` -> search products via CQRS read endpoint (verify Redis cache hit) -> add to guest cart -> merge into user cart.

### Phase 3: Checkout Saga, Payments, Shipping & Notifications (Week 3)
- [ ] **Agent Task 3A:** Build `payment-service` (`:8087`) — `PaymentGatewayAdapter` (Mock + Stripe-ready), ledger, idempotent Kafka authorize/refund handlers.
- [ ] **Agent Task 3B:** Build `order-service` (`:8086`) — CQRS Order Write/Read, `Idempotency-Key`, Saga Orchestrator (`PENDING` -> `INVENTORY_RESERVED` -> `CONFIRMED` + compensations), Outbox poller.
- [ ] **Agent Task 3C:** Build `shipping-service` (`:8089`) — Shipment creation on `shipping.create.cmd`, carrier status updates -> `order-service`.
- [ ] **Agent Task 3D:** Build `notification-service` (`:8088`) — Consumes domain events, sends HTML emails to Mailpit, stores in-app notifications, DLQ handling.
- **Gate 3:** Execute 3 full Saga tests: (1) Happy Path (Order -> Inventory Reserved -> Payment Succeeded -> Confirmed -> Cart Cleared -> Shipment Created -> Email in Mailpit); (2) Out-of-Stock Failure; (3) Payment Declined -> Inventory Compensating Release verified!

### Phase 4: Angular 19 Storefront & Admin Portal (Week 4)
- [ ] **Agent Task 4A:** Bootstrap Angular 19 app (`frontend/ecommerce-ui`), Tailwind/Material, Auth interceptors, Signal stores, Layout.
- [ ] **Agent Task 4B:** Storefront pages (Catalog search/filter, Product detail + variants, Cart drawer, Checkout with `Idempotency-Key`, Order tracking).
- [ ] **Agent Task 4C:** Admin Portal (Product/Variant manager, Inventory adjustment, Order & Shipment dashboard).
- **Gate 4:** Complete browser E2E user journey: Browse -> Add to Cart -> Register/Login (Cart merges) -> Checkout -> Track Order -> Admin marks Delivered.

### Phase 5: Jenkins CI/CD, Observability & Hardening (Week 5)
- [ ] Create production-grade multi-stage `Dockerfile`s for every service and `docker-compose.apps.yml`.
- [ ] Configure `Jenkinsfile` (root + per-service pipelines), Testcontainers CI execution, Trivy image scan.
- [ ] Configure Grafana dashboards (JVM memory/threads, HTTP p95 latency, Kafka consumer lag, Redis hit rate) + Zipkin trace verification across Gateway -> Order -> Inventory -> Payment.
- [ ] Load test checkout & catalog search endpoints (k6 or JMeter) to validate Redis cache, Redisson locks, and Postgres indexes.
- **Gate 5:** Push a commit -> Jenkins builds, runs unit + Testcontainers ITs, scans images, deploys full stack cleanly.

---

## 11. AI-Agent Execution Playbook (How We Will Build This Together)

When executing any task in this plan, each AI agent (or subagent) should receive a bounded prompt referencing this file:
1. **Read `PROJECT_PLAN.md`** (specifically Section 5 Standards + the target service's Section 7 Blueprint).
2. **Scope strictly** to the assigned module/service—never modify unrelated services or bypass `common-kernel` contracts.
3. **Implement in order:**
   - Maven `pom.xml` + `application.yml`
   - Flyway SQL migrations (`V1__...sql`)
   - Domain entities + repositories
   - CQRS Commands/Queries + Services + Kafka/Redis infrastructure
   - REST Controllers + OpenAPI annotations
   - Unit Tests + Testcontainers Integration Tests (`*IT.java`)
4. **Verify before reporting done:** Run `mvn test` and `mvn verify` (with Testcontainers) and report exact pass/fail output.

---

## 12. Progress Tracker

| Phase | Scope | Status |
| :--- | :--- | :--- |
| **Phase 0** | Repo setup, `docker-compose.infra.yml`, `libs/common-kernel` | `NOT_STARTED` |
| **Phase 1** | `discovery-server`, `config-server`, `auth-service`, `api-gateway`, `user-service` | `NOT_STARTED` |
| **Phase 2** | `catalog-service` (CQRS), `inventory-service`, `cart-service` | `NOT_STARTED` |
| **Phase 3** | `payment-service`, `order-service` (Saga+CQRS), `shipping-service`, `notification-service` | `NOT_STARTED` |
| **Phase 4** | Angular 19 Storefront & Admin Portal | `NOT_STARTED` |
| **Phase 5** | Jenkins CI/CD, Docker Compose full stack, Grafana/Zipkin, Load testing | `NOT_STARTED` |
