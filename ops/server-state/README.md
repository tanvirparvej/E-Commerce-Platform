# Server State Snapshot

Everything needed to **rebuild or hand over** the running VM server, AI-readable and committed to the repo. Secrets are deliberately excluded.

```
ops/server-state/
├── README.md                          ← this file: what it is + restore procedure
├── inventory.md                       ← machine, containers, ports, volumes, tunnel, app state
├── cloudflared.config.yml             ← tunnel config (hostnames, ingestion rules)
├── crontab.txt                        ← tunnel persistence cron
├── docker-compose.apps.deployed.yml   ← exact compose file running on the server (apps)
└── docker-compose.infra.deployed.yml  ← exact compose file running on the server (infra)
```

Related: [SERVER_RECOVERY_RUNBOOK.md](../../SERVER_RECOVERY_RUNBOOK.md) (what to do after a power cut / VM restart).

---

## Restore procedure (rebuild from scratch)

### 1. Machine
- Ubuntu Server VM (VMware), hostname `tanvirdev`, user `tanvir` with sudo.
- Fixed IP `192.168.0.200` (or update IP references everywhere if different).
- Install: `docker`, `docker compose`, `git`, `cron`, `curl`.

### 2. Application
```bash
# build jars on a dev machine with Maven + JDK 21
mvn -q package -DskipTests

# on the server
mkdir -p /home/tanvir/ecommerce-apps/jars
# copy every service jar into jars/, plus ui/ (built Angular output + Dockerfile + nginx.conf)
# copy the deployed compose files:
cp ops/server-state/docker-compose.apps.deployed.yml  /home/tanvir/ecommerce-apps/docker-compose.yml
cp ops/server-state/docker-compose.infra.deployed.yml /home/tanvir/ecommerce-infra/docker-compose.infra.yml
```
Start the stack (infra first):
```bash
cd /home/tanvir/ecommerce-infra && docker compose -f docker-compose.infra.yml up -d
cd /home/tanvir/ecommerce-apps && docker compose up -d
```

### 3. Data (optional, if restoring an existing shop)
```bash
# restore a database dump
docker exec -i ecom-postgres psql -U postgres -d catalog_db < catalog_db.sql
```
Product images for the UI live in `/home/tanvir/ecommerce-apps/ui/browser/products/`.

### 4. Cloudflare tunnel
```bash
# cloudflared binary
mkdir -p ~/.local/bin
curl -fsSL -o ~/.local/bin/cloudflared https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-amd64
chmod +x ~/.local/bin/cloudflared

# credentials (from your secret backup, NOT from git):
#   ~/.cloudflared/cert.pem
#   ~/.cloudflared/b1dc11be-0a52-464b-985d-a0d7b65e29b0.json
cp ops/server-state/cloudflared.config.yml ~/.cloudflared/config.yml

# start + persist
nohup ~/.local/bin/cloudflared tunnel run ecom-demo > /tmp/cf-tunnel.log 2>&1 &
crontab ops/server-state/crontab.txt
```

### 5. Verify
```bash
docker ps | wc -l                                   # 16
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:4200/actuator/health   # 200
curl -s -o /dev/null -w '%{http_code}\n' https://tanvir-parvej.indevs.in         # 200
```

---

## Rules for keeping this accurate

- Update `inventory.md` whenever containers, ports, hostnames or the tunnel change.
- Re-copy the deployed compose files after editing them on the server.
- **Never** add passwords, tokens, private keys, `cert.pem` or the tunnel credentials JSON here.
