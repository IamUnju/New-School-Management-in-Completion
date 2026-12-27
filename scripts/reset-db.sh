#!/usr/bin/env bash
# DESTROYS the local development database and recreates it empty; Flyway re-applies all migrations
# the next time the API starts. Refuses to run unless SPRING_PROFILES_ACTIVE is dev (or unset).
set -euo pipefail
cd "$(dirname "$0")/.."
PROFILE="${SPRING_PROFILES_ACTIVE:-dev}"
if [[ "$PROFILE" != "dev" ]]; then
  echo "Refusing to reset: SPRING_PROFILES_ACTIVE=$PROFILE (only allowed for dev)" >&2
  exit 1
fi
DB="${POSTGRES_DB:-school_management}"
USER_NAME="${POSTGRES_USER:-school}"
read -r -p "This deletes ALL data in local database '$DB'. Type 'reset' to continue: " answer
[[ "$answer" == "reset" ]] || { echo "Aborted."; exit 1; }
docker compose exec -T postgres psql -U "$USER_NAME" -d postgres -v ON_ERROR_STOP=1 \
  -c "DROP DATABASE IF EXISTS \"$DB\" WITH (FORCE);" \
  -c "CREATE DATABASE \"$DB\" OWNER \"$USER_NAME\";"
echo "Database '$DB' recreated. Start the API to run migrations."
