# ADR 0004: Single-server Docker deployment with CI-built images

- Status: accepted
- Date: 2026-11-30

## Context
Schools in Tanzania need a reliable, affordable service; one well-sized Ubuntu server can serve many schools
(the API is stateless, the heavy parts are PostgreSQL and file storage). The team is small, so deployment must be
repeatable, reversible and need no manual steps on the server after the first set-up.

## Decision
- **Images:** CI builds the `api` and `web` images on every push to `main` and pushes them to GHCR tagged with the
  commit SHA (and `latest`). The server never builds code.
- **Stack:** `docker-compose.prod.yml` runs PostgreSQL, Redis, MinIO, the API, the web app, nginx and certbot on one
  host. Only nginx publishes ports (80, 443). Logs are JSON, rotated by Docker (5 × 20 MB per container).
- **HTTPS:** Let's Encrypt over HTTP-01 (webroot). `init-letsencrypt.sh` obtains the first certificate; the certbot
  container renews it, and nginx reloads every 6 hours to pick it up.
- **Deploy:** `.github/workflows/deploy.yml` runs after a successful CI on `main` (or by hand with a tag), in the
  `production` GitHub environment (optional required reviewers). It copies the compose file, nginx and scripts over
  SSH and runs `deploy.sh <sha>`: backup → pull → up → health check → HTTPS smoke test → automatic rollback to the
  previous tag on failure.
- **Migrations are additive** (expand / contract over two releases) and Flyway ignores migrations it does not know
  (`ignore-migration-patterns: *:future`), so the previous release still starts on a migrated database. A destructive
  change is never needed for a rollback; restoring a backup is the last resort.
- **Backups:** nightly `pg_dump` (custom format, verified with `pg_restore --list`, SHA-256) and an archive of the
  uploaded files, 14 days on the server and optionally copied off-site with rsync; `restore-postgres.sh` restores both.
- **Safety net:** the `prod` profile refuses to start with development settings (`ProductionReadinessCheck`).

## Consequences
- One server is a single point of failure: off-site backups and a written restore procedure are mandatory; the
  measured restore time should be recorded after the first drill.
- Scaling out later means moving PostgreSQL and MinIO to managed services and running several API containers behind
  nginx; the API already keeps no state in memory (JWT, Redis for OTP / limits / caches, ShedLock for jobs).
