# scripts

Developer helpers. Run from anywhere; each script changes to the repository root.

| Script | What it does |
|---|---|
| `dev-up.sh` | Starts PostgreSQL, Redis and MinIO in Docker for local development. |
| `reset-db.sh` | Drops and recreates the local dev database (asks for confirmation; dev profile only). |
| `run-all-tests.sh` | Runs the same checks as CI: backend `mvn verify` and frontend lint, type-check, build. |
| `seed-demo-school.sh [api] [user] [password]` | Registers a demo school (Baby Class to Form 6, streams A/B, current year, all classes) through the API and prints the administrator's sign-in. Needs `curl` and `python3`. |
