#!/usr/bin/env bash
# Nightly backup: PostgreSQL (pg_dump custom format, verified) and uploaded files (MinIO / local storage volume),
# with retention and an optional off-site copy. Run from cron on the server (see install-backup-cron.sh):
#   30 1 * * * /opt/school-management/infrastructure/backup/backup-postgres.sh >> /var/log/school-backup.log 2>&1
#
# Settings (from the project's .env, or the environment):
#   COMPOSE_FILE           compose file of the running stack   (default: docker-compose.prod.yml if present)
#   BACKUP_DIR             where backups are written           (default: <project>/backups)
#   BACKUP_RETENTION_DAYS  days to keep local backups          (default: 14)
#   BACKUP_REMOTE          optional rsync target, e.g. backup@10.0.0.5:/srv/school-backups
#   BACKUP_FILES           also archive uploaded files: true/false (default: true)
# Restore: infrastructure/backup/restore-postgres.sh <file.dump>
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/../.." && pwd)"
if [[ -f "$PROJECT_DIR/.env" ]]; then
  set -a; source "$PROJECT_DIR/.env"; set +a
fi

if [[ -z "${COMPOSE_FILE:-}" ]]; then
  if [[ -f "$PROJECT_DIR/docker-compose.prod.yml" && -n "${DOMAIN:-}" ]]; then
    COMPOSE_FILE="$PROJECT_DIR/docker-compose.prod.yml"
  else
    COMPOSE_FILE="$PROJECT_DIR/docker-compose.yml"
  fi
fi
COMPOSE=(docker compose -f "$COMPOSE_FILE" --project-directory "$PROJECT_DIR")
BACKUP_DIR="${BACKUP_DIR:-$PROJECT_DIR/backups}"
[[ "$BACKUP_DIR" = /* ]] || BACKUP_DIR="$PROJECT_DIR/$BACKUP_DIR"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-14}"
DB="${POSTGRES_DB:-school_management}"
DB_USER="${POSTGRES_USER:-school}"
STAMP="$(date +%Y%m%d-%H%M%S)"
DUMP="$BACKUP_DIR/${DB}-${STAMP}.dump"
FILES="$BACKUP_DIR/files-${STAMP}.tar.gz"

log() { echo "[$(date -Is)] $*"; }
fail() { log "ERROR: $*"; exit 1; }

mkdir -p "$BACKUP_DIR"
chmod 700 "$BACKUP_DIR"

# ---- database: custom format is compressed and lets pg_restore restore in parallel or table by table
log "Backing up database $DB ($COMPOSE_FILE)"
"${COMPOSE[@]}" exec -T postgres pg_dump -U "$DB_USER" -d "$DB" --format=custom --compress=6 --no-owner > "$DUMP.partial" \
  || fail "pg_dump failed"
# a dump that pg_restore cannot list is useless: check it before it replaces anything
"${COMPOSE[@]}" exec -T postgres pg_restore --list < "$DUMP.partial" > /dev/null || fail "the dump cannot be read back"
mv "$DUMP.partial" "$DUMP"
sha256sum "$DUMP" > "$DUMP.sha256"
log "Database: $DUMP ($(du -h "$DUMP" | cut -f1))"

# ---- uploaded files (photos, documents, assignments): the storage volume, read-only
if [[ "${BACKUP_FILES:-true}" == "true" ]]; then
  STORE_SERVICE=minio
  STORE_PATH=/data
  if ! "${COMPOSE[@]}" ps --status running -q minio > /dev/null 2>&1 || [[ -z "$("${COMPOSE[@]}" ps --status running -q minio)" ]]; then
    STORE_SERVICE=api
    STORE_PATH=/app/data/storage
  fi
  CONTAINER="$("${COMPOSE[@]}" ps -q "$STORE_SERVICE")"
  if [[ -n "$CONTAINER" ]]; then
    log "Archiving uploaded files from $STORE_SERVICE:$STORE_PATH"
    docker run --rm --volumes-from "$CONTAINER:ro" -v "$BACKUP_DIR:/backup" alpine:3.20 \
      tar czf "/backup/$(basename "$FILES").partial" -C "$STORE_PATH" . || fail "file archive failed"
    mv "$FILES.partial" "$FILES"
    sha256sum "$FILES" > "$FILES.sha256"
    log "Files: $FILES ($(du -h "$FILES" | cut -f1))"
  else
    log "No storage container running; files skipped"
  fi
fi

# ---- retention
log "Removing local backups older than $RETENTION_DAYS days"
find "$BACKUP_DIR" -maxdepth 1 -type f \( -name "${DB}-*.dump*" -o -name "files-*.tar.gz*" -o -name "${DB}-*.sql.gz" \) \
  -mtime +"$RETENTION_DAYS" -delete

# ---- off-site copy (a backup on the same disk does not survive a lost server)
if [[ -n "${BACKUP_REMOTE:-}" ]]; then
  log "Copying to $BACKUP_REMOTE"
  TO_COPY=("$DUMP" "$DUMP.sha256")
  [[ -f "$FILES" ]] && TO_COPY+=("$FILES" "$FILES.sha256")
  rsync -a --chmod=F600 "${TO_COPY[@]}" "$BACKUP_REMOTE/" || fail "off-site copy failed (local backup is kept)"
fi
log "Backup finished"
