# Production runbook

One Ubuntu server (22.04 or 24.04 LTS) runs the whole system with `docker-compose.prod.yml`. Sizing for up to about
30 schools / 15 000 students: 4 vCPU, 8 GB RAM, 100 GB SSD (more disk for many scanned documents).

## 1. Prepare the server (once)
```bash
# as root
apt update && apt -y upgrade
apt -y install ca-certificates curl rsync ufw unattended-upgrades
curl -fsSL https://get.docker.com | sh
adduser --disabled-password --gecos "" deploy && usermod -aG docker deploy
install -d -o deploy -g deploy /opt/school-management
ufw allow OpenSSH && ufw allow 80/tcp && ufw allow 443/tcp && ufw --force enable
timedatectl set-timezone Africa/Dar_es_Salaam
```
Put the GitHub Actions deploy key's public half in `/home/deploy/.ssh/authorized_keys`. Disable SSH password log-in
(`PasswordAuthentication no` in `/etc/ssh/sshd_config`).

Point the DNS record of the chosen name (e.g. `shule.example.co.tz`) to the server's address.

## 2. Configure (once)
```bash
# as deploy, in /opt/school-management
cp .env.example .env && chmod 600 .env     # copy .env.example from the repository first
```
Fill in at least: `DOMAIN`, `LETSENCRYPT_EMAIL`, `IMAGE_PREFIX` (`ghcr.io/<owner>/<repo>`, lower case),
`POSTGRES_PASSWORD`, `REDIS_PASSWORD`, `MINIO_ROOT_USER`, `MINIO_ROOT_PASSWORD`, `JWT_SECRET`
(`openssl rand -base64 48`), the payment aggregator (`PAYMENT_GATEWAY_PROVIDER=AGGREGATOR`,
`PAYMENT_WEBHOOK_SECRET`, `PAYMENT_GATEWAY_BASE_URL`, `PAYMENT_GATEWAY_API_KEY`, `PAYMENT_GATEWAY_VENDOR_ID`), the
SMS provider (`SMS_PROVIDER=beem` + keys), `BOOTSTRAP_SUPERADMIN_PASSWORD` (first start only), and optionally
`METRICS_PASSWORD`, `BACKUP_REMOTE`, mail settings.

The API checks these on start-up and refuses to run with development values (log line `Production check: …`).

## 3. First start
In GitHub: Settings → Environments → `production`: add the secrets listed at the top of
`.github/workflows/deploy.yml` (and optionally required reviewers), and the variable `PRODUCTION_URL`.
Run **Actions → Deploy → Run workflow** with tag `latest` once (it copies the compose file and scripts), then on the
server:
```bash
cd /opt/school-management
infrastructure/deploy/init-letsencrypt.sh            # first certificate (STAGING=1 for a trial run)
infrastructure/deploy/deploy.sh latest               # start and check the release
infrastructure/backup/install-backup-cron.sh         # nightly backup at 01:30
```
Sign in as the Super Administrator, change the password, then remove `BOOTSTRAP_SUPERADMIN_PASSWORD` from `.env`.
Register the payment callback URL with the aggregator: `https://<DOMAIN>/api/v1/payments/webhooks/aggregator`.

## 4. Releases
Merging to `main` runs CI; when it passes, the Deploy workflow deploys the commit (after approval if configured).
`deploy.sh` makes a backup, pulls the images tagged with the commit SHA, starts them, waits for the API to be healthy,
checks `https://<DOMAIN>` and the API, and rolls back to the previous tag (kept in `.deployed-tag`) if anything fails.

Roll back by hand: Actions → Deploy → Run workflow with an earlier commit SHA, or on the server
`infrastructure/deploy/deploy.sh <sha>`.

Rules for database changes: migrations only add (new tables, nullable columns, indexes). Renaming or dropping is done
in two releases: first stop using the column, later drop it.

## 5. Backups and restore
- Nightly at 01:30: `backups/school_management-<date>.dump` (+ `.sha256`) and `backups/files-<date>.tar.gz`,
  14 days kept (`BACKUP_RETENTION_DAYS`), copied to `BACKUP_REMOTE` when set. Log: `/var/log/school-backup.log`.
- Every deployment also takes a backup first.
- Restore (stops the API, replaces the database and files, starts the API):
  ```bash
  infrastructure/backup/restore-postgres.sh backups/school_management-20270301-013000.dump backups/files-20270301-013000.tar.gz
  ```
- **Test a restore every term** on a spare machine or a copy of the server, and note how long it took.

## 6. Daily operations
| Task | Command (in /opt/school-management) |
|---|---|
| Status | `docker compose -f docker-compose.prod.yml ps` |
| API log | `docker compose -f docker-compose.prod.yml logs -f --tail 200 api` |
| nginx access log (JSON) | `docker compose -f docker-compose.prod.yml logs -f nginx` |
| Restart the API | `docker compose -f docker-compose.prod.yml restart api` |
| Database shell | `docker compose -f docker-compose.prod.yml exec postgres psql -U school school_management` |
| Disk space | `df -h && docker system df` |
| Certificate expiry | `docker compose -f docker-compose.prod.yml run --rm certbot certificates` |

Health: `https://<DOMAIN>/actuator/health/readiness` answers `{"status":"UP"}`.

## 7. Monitoring
Prometheus scrapes `http://api:8080/actuator/prometheus` inside the Docker network with HTTP Basic credentials
`METRICS_USERNAME` / `METRICS_PASSWORD` (see `infrastructure/monitoring/README.md`). Alert at least on: API not
healthy, 5xx rate, disk above 80 %, last successful backup older than 26 hours, certificate expiring within 14 days.

## 8. Incidents
- **API does not start:** read the first `ERROR` lines of the API log. `Production check:` lines name the setting.
- **Too many 429 answers from one school:** many users behind one address; raise `RATE_LIMIT_CLIENT_PER_MINUTE`
  (and the nginx `api` zone) rather than switching limits off.
- **Suspected leak of a secret:** rotate it in `.env`, then `deploy.sh <current tag>`. Rotating `JWT_SECRET` signs
  everyone out.
- **Lost server:** new server (steps 1–3), copy the latest off-site backup, run `restore-postgres.sh`, update DNS.
