#!/usr/bin/env bash
# Deploys a release on the production server (called by .github/workflows/deploy.yml over SSH, or by hand):
#
#   infrastructure/deploy/deploy.sh <image-tag>        # e.g. the git commit SHA built by CI, or "latest"
#
# Steps: backup → pull images → start → wait until the API is healthy → smoke test over HTTPS. If any check fails,
# the previous release (kept in .deployed-tag) is started again. Database migrations only ever add, so the previous
# release still runs on the migrated database (spring.flyway.ignore-migration-patterns=*:future).
set -euo pipefail

TAG="${1:?usage: deploy.sh <image-tag>}"
PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$PROJECT_DIR"
set -a; source .env; set +a
: "${DOMAIN:?set DOMAIN in .env}"
: "${IMAGE_PREFIX:?set IMAGE_PREFIX in .env}"
COMPOSE=(docker compose -f docker-compose.prod.yml)
STATE_FILE="$PROJECT_DIR/.deployed-tag"
PREVIOUS="$(cat "$STATE_FILE" 2>/dev/null || true)"
HEALTH_TIMEOUT="${HEALTH_TIMEOUT:-300}"

log() { echo "[$(date -Is)] $*"; }

wait_healthy() {
  local deadline=$((SECONDS + HEALTH_TIMEOUT)) id status
  while (( SECONDS < deadline )); do
    id="$("${COMPOSE[@]}" ps -q api)"
    status="$(docker inspect -f '{{.State.Health.Status}}' "$id" 2>/dev/null || echo starting)"
    [[ "$status" == healthy ]] && return 0
    [[ "$status" == unhealthy ]] && return 1
    sleep 5
  done
  return 1
}

smoke_test() {
  curl -fsS --max-time 10 "https://$DOMAIN/actuator/health/readiness" | grep -q '"UP"' \
    && curl -fsS --max-time 10 -o /dev/null "https://$DOMAIN/" \
    && curl -fsS --max-time 10 "https://$DOMAIN/api/v1/system/ping" > /dev/null
}

start_release() {
  export IMAGE_TAG="$1"
  "${COMPOSE[@]}" pull api web
  "${COMPOSE[@]}" up -d --remove-orphans
}

log "Deploying $IMAGE_PREFIX:{api,web}:$TAG (previous: ${PREVIOUS:-none})"
if [[ -n "$PREVIOUS" ]]; then
  log "Backup before the release"
  "$PROJECT_DIR/infrastructure/backup/backup-postgres.sh"
fi

start_release "$TAG"
if wait_healthy && smoke_test; then
  echo "$TAG" > "$STATE_FILE"
  docker image prune -f > /dev/null
  log "Release $TAG is live on https://$DOMAIN"
  exit 0
fi

log "Release $TAG failed its checks; recent API log:"
"${COMPOSE[@]}" logs --tail 80 api || true
if [[ -n "$PREVIOUS" && "$PREVIOUS" != "$TAG" ]]; then
  log "Rolling back to $PREVIOUS"
  start_release "$PREVIOUS"
  if wait_healthy && smoke_test; then
    log "Rolled back to $PREVIOUS"
  else
    log "Rollback to $PREVIOUS is not healthy either — check the server now"
  fi
fi
exit 1
