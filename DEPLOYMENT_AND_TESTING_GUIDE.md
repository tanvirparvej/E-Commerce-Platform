# E-Commerce Platform — Complete Deployment, Environment & UI Testing Guide

> **Audience:** Developers, QA testers, and AI agents setting up a fresh workstation or VM to build, deploy, and verify the entire platform end-to-end.

---

## 1. System Overview & Service Map

| Layer | Service / Container | Port | Database / Store | Short Description |
| :--- | :--- | :--- | :--- | :--- |
| **Infra** | `ecom-postgres` (`postgres:16-alpine`) | `5432` | 8 isolated DBs | PostgreSQL server initialized with 1 DB per microservice (`infra/postgres/init-databases.sql`). |
| **Infra** | `ecom-redis` (`redis:7-alpine`) | `6379` | Redis | Cart storage, API Gateway rate limiting, and JWT logout blacklist. |
| **Infra** | `ecom-kafka` (`apache/kafka:3.8.1`) | `9092` / `29092` | KRaft | Event bus for outbox events, Saga orchestration, and cross-service sync. |
| **Platform** | `discovery-server` | `8761` | — | Netflix Eureka service registry (`http://localhost:8761`). |
| **Platform** | `config-server` | `8888` | — | Centralized Spring Cloud Config server (Docker/prod profile). |
| **Platform** | `api-gateway` | `8080` | Redis | Reactive Spring Cloud Gateway: JWT validation (JWKS), rate limiting, and routing (`/api/v1/**`). |
| **Core** | `auth-service` | `8081` | `auth_db` | Registration, login, RS256 JWT + JWKS (`/.well-known/jwks.json`), refresh tokens, RBAC, outbox events. |
| **Core** | `user-service` | `8082` | `user_db` | Customer profiles (synced via `auth.user.registered`) and shipping address CRUD. |
| **Core** | `catalog-service` | `8083` | `catalog_db` | CQRS product & category management, PostgreSQL `tsvector` search, publishes `catalog.product.created`. |
| **Core** | `inventory-service` | `8084` | `inventory_db` | Stock levels, optimistic locking, Saga stock reservation & compensation release. |
| **Core** | `cart-service` | `8085` | Redis | Guest (`X-Guest-Id`) and authenticated user shopping carts + guest-to-user merge. |
| **Core** | `order-service` | `8086` | `order_db` | CQRS orders, `Idempotency-Key` protection, and checkout Saga orchestrator. |
| **Core** | `payment-service` | `8087` | `payment_db` | Payment processing & Saga payment events (`payment.succeeded` / `payment.failed`). |
| **Core** | `notification-service` | `8088` | `notification_db` | Order/payment notification log & email dispatch (Mailpit in Docker). |
| **Core** | `shipping-service` | `8089` | `shipping_db` | Shipment creation and tracking updates triggered on confirmed orders. |
| **BFF** | `storefront-bff` | `8091` | — | Backend-for-Frontend aggregating `catalog-service` + live `inventory-service` stock for the UI. |
| **Frontend** | `ecommerce-ui` (Angular 22) | `4200` | — | Customer Storefront, Account portal, and Admin Dashboard. |

Optional observability & tooling containers (`docker-compose.infra.yml` profiles `tools` / `observability`):
- **Kafka UI** (`:8090`), **Mailpit** (`:8025` UI / `:1025` SMTP), **Zipkin** (`:9411`), **Prometheus** (`:9090`), **Grafana** (`:3000`).

---

## 2. New Device / Agent Environment Setup

Use this section when provisioning a brand-new Windows or Ubuntu/Linux machine.

### Required Toolchain Versions
- **Java:** JDK 21 (Eclipse Temurin `21.x`)
- **Maven:** `3.9.x`
- **Node.js & npm:** Node `22.x`+ (tested with `v26.13.1`, npm `11.20.0`)
- **Angular CLI:** `22.x` (`@angular/cli`)
- **Docker & Docker Compose:** Docker Engine `24+` / Docker Desktop + Compose v2+
- **Git:** `2.40+`

### A. Windows 10/11 Setup (PowerShell)
```powershell
# 1. Install Java 21 (Temurin), Maven, Node.js, Git via winget
winget install EclipseAdoptium.Temurin.21.JDK
winget install Apache.Maven
winget install OpenJS.NodeJS.LTS
winget install Git.Git

# 2. Verify installations (open a new PowerShell window first)
java -version
mvn -version
node -v
npm -v
git --version

# 3. Install Angular CLI globally (optional; npx ng also works)
npm install -g @angular/cli@22
```

### B. Ubuntu / Debian VM Setup (Docker Host)
```bash
# 1. Update packages and install prerequisites
sudo apt-get update && sudo apt-get install -y curl git ca-certificates gnupg

# 2. Install Docker Engine & Docker Compose plugin
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER
newgrp docker

# 3. Verify Docker
docker --version
docker compose version

# 4. (Optional if building on Linux) Install Java 21, Maven, Node.js
sudo apt-get install -y openjdk-21-jdk maven
curl -fsSL https://deb.nodesource.com/setup_22.x | sudo -E bash -
sudo apt-get install -y nodejs
```

### C. Clone & Verify Build
```bash
git clone <your-repo-url> E-Commerce-Platform
cd E-Commerce-Platform

# Build shared kernel & all backend modules (skip tests for fast packaging)
mvn clean install -DskipTests -T 1C

# Install frontend dependencies
cd frontend/ecommerce-ui
npm ci
cd ../..
```

---

## 3. Infrastructure Containers Setup (`docker-compose.infra.yml`)

The infrastructure stack runs PostgreSQL, Redis, and Kafka inside a shared Docker network named `ecommerce-net`.

### Step 1: Start Core Infra
Run on the Docker host (e.g., `192.168.0.200` or `localhost`):
```bash
# If running locally instead of 192.168.0.200, set KAFKA_ADVERTISED_HOST=localhost
export KAFKA_ADVERTISED_HOST=192.168.0.200   # or localhost
docker compose -f docker-compose.infra.yml up -d
```
*(PowerShell: `$env:KAFKA_ADVERTISED_HOST="localhost"; docker compose -f docker-compose.infra.yml up -d`)*

### Step 2: Verify Infra Health & Databases
```bash
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
```
All 3 containers (`ecom-postgres`, `ecom-redis`, `ecom-kafka`) must show `(healthy)`.

Verify all 8 databases were created by `infra/postgres/init-databases.sql`:
```bash
docker exec -it ecom-postgres psql -U postgres -c "\l"
```
Expected databases: `auth_db`, `user_db`, `catalog_db`, `inventory_db`, `order_db`, `payment_db`, `shipping_db`, `notification_db`.

### Step 3: Optional Dev/Observability Tools
```bash
# Start Kafka UI (:8090) and Mailpit (:8025)
docker compose -f docker-compose.infra.yml --profile tools up -d

# Start Zipkin (:9411), Prometheus (:9090), Grafana (:3000)
docker compose -f docker-compose.infra.yml --profile observability up -d
```

---

## 4. Deploying the Application Stack

Choose **Option A** for an 8 GB RAM dev laptop (infra on VM or local Docker, apps running natively) or **Option B** for a Docker host with **at least 6–8 GB free RAM**.

---

### Option A: Hybrid / Local Run (Recommended for 8 GB RAM Devices)

By default, every service's `application.yml` points to:
- `DB_HOST`: `192.168.0.200`
- `REDIS_HOST`: `192.168.0.200`
- `KAFKA_BOOTSTRAP_SERVERS`: `192.168.0.200:9092`

If your infra containers are on `localhost` instead of `192.168.0.200`, set these environment variables in your shell before starting services:
```powershell
$env:DB_HOST="localhost"
$env:REDIS_HOST="localhost"
$env:KAFKA_BOOTSTRAP_SERVERS="localhost:9092"
```

#### Step 1: Package Backend JARs
```powershell
mvn package -DskipTests -T 1C
```

#### Step 2: Start Backend Services in Order
Open separate terminals (or background jobs) and run the packaged JARs with capped heap (`-Xmx256m`) so all services fit comfortably:

1. **Discovery Server (`:8761`):**
   ```powershell
   java -Xmx192m -jar platform/discovery-server/target/discovery-server-0.0.1-SNAPSHOT.jar
   ```
2. **Auth Service (`:8081`):** *(required before API Gateway so JWKS is available)*
   ```powershell
   java -Xmx256m -jar services/auth-service/target/auth-service-0.0.1-SNAPSHOT.jar
   ```
3. **Domain Services & BFF** *(can be started in parallel)*:
   ```powershell
   java -Xmx256m -jar services/user-service/target/user-service-0.0.1-SNAPSHOT.jar
   java -Xmx256m -jar services/catalog-service/target/catalog-service-0.0.1-SNAPSHOT.jar
   java -Xmx256m -jar services/inventory-service/target/inventory-service-0.0.1-SNAPSHOT.jar
   java -Xmx256m -jar services/cart-service/target/cart-service-0.0.1-SNAPSHOT.jar
   java -Xmx256m -jar services/order-service/target/order-service-0.0.1-SNAPSHOT.jar
   java -Xmx256m -jar services/payment-service/target/payment-service-0.0.1-SNAPSHOT.jar
   java -Xmx256m -jar services/notification-service/target/notification-service-0.0.1-SNAPSHOT.jar
   java -Xmx256m -jar services/shipping-service/target/shipping-service-0.0.1-SNAPSHOT.jar
   java -Xmx256m -jar bff/storefront-bff/target/storefront-bff-0.0.1-SNAPSHOT.jar
   ```
4. **API Gateway (`:8080`):**
   ```powershell
   java -Xmx256m -jar platform/api-gateway/target/api-gateway-0.0.1-SNAPSHOT.jar
   ```

#### Step 3: Start Angular UI (`:4200`)
```powershell
cd frontend/ecommerce-ui
npm start
```
Open **`http://localhost:4200`**. `proxy.conf.json` automatically forwards `/api/**` to `http://localhost:8080`.

---

### Option B: Full Docker Deployment (`docker-compose.apps.yml`)

> **Resource Requirement:** `docker-compose.apps.yml` runs 14 containers with `mem_limit` totaling ~`4.2 GiB` on top of `~1.5 GiB` for core infra. Ensure the Docker host has **at least 6 GB RAM (8 GB recommended)**.

1. Ensure `docker-compose.infra.yml` is already up (so the `ecommerce-net` network and DBs exist).
2. Build and launch all application containers:
   ```bash
   docker compose -f docker-compose.apps.yml up -d --build
   ```
3. Wait ~60–90 seconds for Spring Boot services to pass health checks and register with Eureka:
   ```bash
   docker compose -f docker-compose.apps.yml ps
   ```
4. Open the UI at **`http://<VM_IP>:4200`** (e.g., `http://192.168.0.200:4200`). Nginx inside `ecom-ui` proxies `/api/` to `http://api-gateway:8080/api/`.

---

## 5. Granting Admin Access (`ROLE_ADMIN`)

`auth_db` seeds `ROLE_CUSTOMER` and `ROLE_ADMIN` on startup, but **no default admin user is pre-created** for security. To access `/admin/**` in the UI:

1. Register a normal account via the UI at `/auth/register` (e.g., `admin@example.com`).
2. Grant `ROLE_ADMIN` to that user in `auth_db`:
   ```bash
   docker exec -it ecom-postgres psql -U postgres -d auth_db -c "
   INSERT INTO user_roles (user_id, role_id)
   SELECT u.id, r.id
   FROM users_auth u, roles r
   WHERE u.email = 'admin@example.com' AND r.name = 'ROLE_ADMIN'
   ON CONFLICT DO NOTHING;"
   ```
3. **Log out and log back in** in the UI so your new JWT contains `ROLE_ADMIN`.

---

## 6. Complete UI End-to-End Test Flows

Run these flows in order from the browser (`http://localhost:4200` or `http://<VM_IP>:4200`) to verify every microservice and Kafka Saga path.

### Flow 1: Registration, Login & Profile Sync
- **Services tested:** `api-gateway`, `auth-service`, `kafka`, `user-service`
1. Go to `/auth/register` and create a customer account.
2. Verify automatic login (or log in at `/auth/login`).
3. Navigate to `/account/profile` — confirm your user profile was created via the `auth.user.registered` Kafka event.
4. Go to `/account/addresses`, add a shipping address, edit it, and confirm it persists on page reload.

### Flow 2: Admin Catalog & Inventory Setup
- **Services tested:** `catalog-service`, `kafka`, `inventory-service`
1. Log in with your `ROLE_ADMIN` account and navigate to `/admin`.
2. Open `/admin/categories` and create a category (e.g., `Electronics`).
3. Open `/admin/products` and create a product (e.g., `Wireless Headphones`, price `99.99`).
   - *Verify:* `catalog-service` publishes `catalog.product.created` to Kafka, which initializes an inventory record in `inventory-service`.
4. Open `/admin/inventory`, find the new product, and adjust stock to `10` units.

### Flow 3: Storefront Browsing & Guest-to-User Cart Merge
- **Services tested:** `storefront-bff`, `catalog-service`, `inventory-service`, `cart-service` (Redis)
1. **Log out** first so you are browsing as a guest.
2. Open `/` and `/products` — verify products and live stock badges load (served by `storefront-bff`).
3. Click a product (`/products/:slug`) and click **Add to Cart**.
4. Open `/cart` and confirm the item appears in the guest cart.
5. Click **Login** (`/auth/login`), sign in as your customer account, and return to `/cart`.
   - *Verify:* The guest cart items are merged into your authenticated user cart.

### Flow 4: Checkout & Saga Order Lifecycle (Happy Path)
- **Services tested:** `order-service`, `inventory-service`, `payment-service`, `shipping-service`, `notification-service`
1. From `/cart`, proceed to `/checkout`.
2. Select a saved shipping address and submit the order.
3. You are redirected to `/orders/:id`. Refresh or watch the status transition to **`CONFIRMED`** and verify shipment details appear.
4. Check `/account/orders` to see the order in history.
5. Check `/account/notifications` to confirm order/payment notifications were recorded.
6. Log in as admin and open `/admin/orders` to verify the order is visible in the admin panel.

### Flow 5: Logout & Token Blacklist
- **Services tested:** `auth-service`, `api-gateway`, `redis`
1. Click **Logout** in the header.
2. Attempt to navigate directly to `/account/profile` or `/checkout` — confirm you are redirected to `/auth/login` and protected `/api/v1/**` calls return `401 Unauthorized`.

---

## 7. Quick Troubleshooting & Health Checks

- **Eureka Service Registry:** `http://localhost:8761` (when `EUREKA_ENABLED=true`)
- **API Gateway Health:** `http://localhost:8080/actuator/health`
- **Individual Service Health:** `http://localhost:<PORT>/actuator/health`
- **Common Issues:**
  - **401 on every API call after restart:** `auth-service` generates an ephemeral RSA keypair on startup if `AUTH_RSA_PRIVATE_KEY_PEM` is not set. Restarting `auth-service` invalidates previously issued JWTs — log out and log back in.
  - **Gateway fails to start:** Ensure `auth-service` (`:8081`) is already up so `api-gateway` can reach `/.well-known/jwks.json`, or wait for retry.
  - **Kafka connection refused locally:** Ensure `KAFKA_ADVERTISED_HOST` in `docker-compose.infra.yml` matches the IP/hostname your local services use to reach Kafka (`192.168.0.200` or `localhost`).
  - **Admin routes redirect to `/`:** Verify `ROLE_ADMIN` was inserted in `auth_db` and you logged in *after* assigning the role.
