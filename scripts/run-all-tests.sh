#!/usr/bin/env bash
# Runs every check CI runs: backend tests (needs Docker for Testcontainers) and frontend lint/type-check/build.
set -euo pipefail
cd "$(dirname "$0")/.."
echo "==> Backend"
(cd backend && mvn -B -ntp verify)
echo "==> Frontend"
(cd frontend && npm ci && npm run lint && npm run type-check && npm run build)
echo "All checks passed."
