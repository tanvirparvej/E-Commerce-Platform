# Server State Inventory

Snapshot of the running VM server. Regenerate/update when the deployment changes.
**No secrets are stored here** (see "Secrets you must back up separately").

## Machine

| Item | Value |
|---|---|
| OS | Ubuntu 26.04.1 LTS, kernel 7.0.0-48-generic |
| Hostname | `tanvirdev` |
| LAN IP | `192.168.0.200` (fixed) |
| SSH | `ssh tanvir@192.168.0.200` (sshd enabled at boot) |
| Virtualization | VMware Workstation, open-vm-tools active |
| Disk | 18 GB LVM root, ~88% used (watch this) |
| Users | `tanvir` (sudo, deployment owner) |

## Public access (Cloudflare Tunnel)

| Item | Value |
|---|---|
| Domain | `tanvir-parvej.indevs.in` (Cloudflare-hosted) |
| Tunnel | `ecom-demo` / id `b1dc11be-0a52-464b-985d-a0d7b65e29b0` |
| Web | `tanvir-parvej.indevs.in` → `http://localhost:4200` |
| SSH | `ssh.tanvir-parvej.indevs.in` → `ssh://localhost:22` (Cloudflare Access protected) |
| Binary | `~/.local/bin/cloudflared` (2026.12.0) |
| Config | `~/.cloudflared/config.yml` (copy: `cloudflared.config.yml`) |
| Process control | cron `@reboot` + 5-minute watchdog (copy: `crontab.txt`) |

## Containers (16)

| Group | Containers | Ports |
|---|---|---|
| Infra | `ecom-postgres` (postgres:16-alpine), `ecom-redis` (redis:7-alpine), `ecom-kafka` (apache/kafka:3.8.1) | 5432, 6379, 9092 |
| Platform | `ecom-discovery-server`, `ecom-api-gateway` | 8761, 8080 |
| Services | `ecom-auth-service` 8081 · `ecom-user-service` 8082 · `ecom-catalog-service` 8083 · `ecom-inventory-service` 8084 · `ecom-cart-service` 8085 · `ecom-order-service` 8086 · `ecom-payment-service` 8087 · `ecom-notification-service` 8088 · `ecom-shipping-service` 8089 | 8081–8089 |
| BFF / UI | `ecom-storefront-bff` 8091 · `ecom-ui` (nginx) 4200→80 | 8091, 4200 |

All containers use `restart: unless-stopped`.

## Compose projects (deployed copies)

| Project | Path on server | Copy |
|---|---|---|
| ecommerce-apps | `/home/tanvir/ecommerce-apps/docker-compose.yml` | `docker-compose.apps.deployed.yml` |
| ecommerce-infra | `/home/tanvir/ecommerce-infra/docker-compose.infra.yml` | `docker-compose.infra.deployed.yml` |

The deployed copies differ from the repo's `docker-compose.*.yml` (they use prebuilt jars from `/home/tanvir/ecommerce-apps/jars/` and include the CORS origin setting).

## Persistent data

Docker volumes: `ecommerce-infra_postgres_data`, `ecommerce-infra_kafka_data`, `ecommerce-infra_redis_data`, `jenkins_home` (+ 2 anonymous).

Databases in Postgres: `auth_db`, `catalog_db`, `inventory_db`, `notification_db`, `order_db`, `payment_db`, `shipping_db`, `user_db`.

## Application state

- Web admin account: `mdtanvirsiddique12@gmail.com` (ROLE_ADMIN + ROLE_CUSTOMER) — password not stored here.
- Catalog: 92 products (58 real catalogue photos + 34 branded placeholders), categories `Three-Piece` and `Saree`, 20 units stock per SKU.

## Secrets you must back up separately (NOT in git)

- `~/.cloudflared/cert.pem` and `~/.cloudflared/b1dc11be-….json` (tunnel credentials)
- SSH private key(s) used to reach the VM
- `/home/tanvir/ecommerce-apps/.env` if present (DB/Grafana passwords)
- Database dumps (`pg_dump`) of the 8 databases
- Cloudflare account/Zero Trust access

Keep those in a password manager or encrypted backup, never in this repo.
