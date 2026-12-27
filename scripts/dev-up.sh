#!/usr/bin/env bash
# Starts PostgreSQL, Redis and MinIO for local development (API and web run from your IDE / npm).
set -euo pipefail
cd "$(dirname "$0")/.."
docker compose up -d postgres redis minio
echo "PostgreSQL: localhost:5432  Redis: localhost:6379  MinIO console: http://localhost:9001"
echo "Run the API:  cd backend && mvn spring-boot:run      (profile dev, Swagger at http://localhost:8080/swagger-ui)"
echo "Run the web:  cd frontend && npm run dev              (http://localhost:5173)"
