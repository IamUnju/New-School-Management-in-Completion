#!/usr/bin/env bash
# Restores a database backup made by backup-postgres.sh (and optionally the uploaded files).
#
#   infrastructure/backup/restore-postgres.sh backups/school_management-20270301-013000.dump [files-20270301-013000.tar.gz] --yes
#
# What it does: checks the checksum, stops the API (nobody writes meanwhile), recreates the database, restores the
# dump, restores the files archive into the storage volume when given, and starts the API again (Flyway then applies
# any newer migrations). Without --yes it asks for confirmation, because the current data is replaced.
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
DB="${POSTGRES_DB:-school_management}"
DB_USER="${POSTGRES_USER:-school}"

DUMP=""; FILES=""; YES=false
for arg in "$@"; do
  case "$arg" in
    --yes) YES=true ;;
    *.dump) DUMP="$arg" ;;
    *.tar.gz) FILES="$arg" ;;
    *) echo "Unknown argument: $arg" >&2; exit 2 ;;
  esac
done
[[ -n "$DUMP" && -f "$DUMP" ]] || { echo "Usage: $0 <backup.dump> [files.tar.gz] [--yes]" >&2; exit 2; }

for f in "$DUMP" ${FILES:+"$FILES"}; do
  if [[ -f "$f.sha256" ]]; then
    (cd "$(dirname "$f")" && sha256sum -c "$(basename "$f").sha256") || { echo "Checksum mismatch: $f" >&2; exit 1; }
  fi
done

if [[ "$YES" != true ]]; then
  read -r -p "This REPLACES database '$DB'${FILES:+ and all uploaded files} with the backup. Type RESTORE to continue: " answer
  [[ "$answer" == "RESTORE" ]] || { echo "Cancelled."; exit 1; }
fi

echo "[$(date -Is)] Stopping the API"
"${COMPOSE[@]}" stop api
echo "[$(date -Is)] Recreating database $DB"
"${COMPOSE[@]}" exec -T postgres psql -v ON_ERROR_STOP=1 -U "$DB_USER" -d postgres \
  -c "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = '$DB' AND pid <> pg_backend_pid();" \
  -c "DROP DATABASE IF EXISTS \"$DB\";" -c "CREATE DATABASE \"$DB\" OWNER \"$DB_USER\";"
echo "[$(date -Is)] Restoring $DUMP"
"${COMPOSE[@]}" exec -T postgres pg_restore -U "$DB_USER" -d "$DB" --no-owner --exit-on-error < "$DUMP"

if [[ -n "$FILES" ]]; then
  STORE_SERVICE=minio; STORE_PATH=/data
  [[ -n "$("${COMPOSE[@]}" ps -q minio 2>/dev/null)" ]] || { STORE_SERVICE=api; STORE_PATH=/app/data/storage; }
  CONTAINER="$("${COMPOSE[@]}" ps -aq "$STORE_SERVICE")"
  echo "[$(date -Is)] Restoring uploaded files into $STORE_SERVICE:$STORE_PATH"
  docker run --rm --volumes-from "$CONTAINER" -v "$(cd "$(dirname "$FILES")" && pwd):/backup:ro" alpine:3.20 \
    sh -c "find '$STORE_PATH' -mindepth 1 -delete && tar xzf '/backup/$(basename "$FILES")' -C '$STORE_PATH'"
  [[ "$STORE_SERVICE" == minio ]] && "${COMPOSE[@]}" restart minio
fi

echo "[$(date -Is)] Starting the API"
"${COMPOSE[@]}" start api
echo "[$(date -Is)] Restore finished. Check the app, then sign in to confirm the data."
