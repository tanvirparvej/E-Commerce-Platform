# Astha Server Recovery Runbook

**Server:** Ubuntu Server VM (VMware) · `tanvir@192.168.0.200` · Docker Compose stack + Cloudflare Tunnel
**Public URL:** https://tanvir-parvej.indevs.in

---

## What happens automatically after a power cut

| Component | Auto-starts? | How |
|---|---|---|
| SSH | ✅ | `ssh.service` enabled at boot |
| Docker | ✅ | `docker.service` enabled at boot |
| All 16 containers | ✅ | restart policy `unless-stopped` |
| Cloudflare tunnel | ✅ | cron `@reboot` (starts ~30 s after boot) + 5-min watchdog |
| PostgreSQL data | ✅ | stored in Docker volumes on disk; auto-recovers from unclean shutdown |

So normally you only need to **power on the VM** and wait 2–3 minutes. The rest comes back by itself.

---

## Step 1 – Power the VM back on

1. If the whole PC was off: start the Windows host first.
2. Open **VMware Workstation/Player** and start the Ubuntu VM (or click *Power On*).
   - The VM does **not** start by itself unless VMware autostart is configured.
3. Wait until the login prompt appears (you can also log in on the VMware console if SSH is not up yet).

## Step 2 – Connect

```bash
ssh tanvir@192.168.0.200
```

If that fails, log in on the VMware console and check the IP:

```bash
ip a          # look for the address on ens33
hostname -I
```

If the IP changed (DHCP), either fix the DHCP reservation on the router or update your SSH command.

## Step 3 – Verify everything came back

```bash
# containers (all 16 should be Up)
docker ps --format 'table {{.Names}}\t{{.Status}}'

# app health (all should print 200)
for p in 8080 8081 8082 8083 8084 8085 8086 8087 8088 8089 8091 8761 4200; do
  echo "$p -> $(curl -s -o /dev/null -w '%{http_code}' --max-time 5 http://localhost:$p/actuator/health)"
done

# tunnel + public URL
pgrep -af "cloudflared tunnel run" || echo "TUNNEL NOT RUNNING"
curl -s -o /dev/null -w 'public: %{http_code}\n' https://tanvir-parvej.indevs.in
```

Expected: 16 containers `Up`, all ports `200`, `public: 200`.

---

## Step 4 – Manual recovery (only if something is missing)

### Containers not running

```bash
# infrastructure first (postgres, redis, kafka)
cd /home/tanvir/ecommerce-infra
docker compose -f docker-compose.infra.yml up -d

# then the application stack
cd /home/tanvir/ecommerce-apps
docker compose up -d

# or a single service
docker compose restart catalog-service
```

Give the Java services ~2 minutes to start (Eureka registration + Kafka).

### Cloudflare tunnel not running

```bash
# check the log first
tail -20 /tmp/cf-tunnel.log

# start it manually
cd ~
nohup ~/.local/bin/cloudflared tunnel run ecom-demo > /tmp/cf-tunnel.log 2>&1 &

# verify
sleep 10 && tail -5 /tmp/cf-tunnel.log     # look for "Registered tunnel connection"
```

### SSH not reachable

```bash
sudo systemctl status ssh
sudo systemctl start ssh
sudo systemctl enable ssh     # should already be enabled
```

---

## Common problems after a power cut

| Symptom | Cause | Fix |
|---|---|---|
| Site returns Cloudflare **error 1033** | Tunnel not connected | Start cloudflared (above); check `/tmp/cf-tunnel.log` |
| Some containers restart-looping | Postgres/Kafka still recovering | Wait 3–5 min; `docker compose restart <service>` |
| `docker ps` shows containers but API 502 | Java service still booting | Wait 1–2 min; check `docker logs <container>` |
| Disk errors / services crash | Disk nearly full (**88 % used, ~2 GB free**) | `docker system prune`, remove old images/build cache |
| Timestamps wrong in logs | Clock not synced yet | `sudo timedatectl set-ntp true` |
| Postgres "database system was not properly shut down" | Power cut during write | Normal — it recovers automatically; just wait |

---

## Health check (quick one-liner)

```bash
docker ps --format '{{.Names}}' | wc -l   # expect 16
curl -s -o /dev/null -w '%{http_code}\n' https://tanvir-parvej.indevs.in   # expect 200
```

---

## Prevention tips

1. **UPS** for the Windows host + router if possible.
2. **Clean disk regularly** — it is at 88 %; a full disk breaks Postgres and Kafka:
   ```bash
   docker builder prune -f
   docker image prune -f
   ```
3. Optional: VMware autostart of the VM so it boots with the host.
4. Keep a recent database backup (a catalog backup was saved at `/tmp/catalog_db_backup_*.sql`; move backups off `/tmp` so they survive reboot).
