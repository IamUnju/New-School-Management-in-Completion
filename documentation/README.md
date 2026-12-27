# documentation

- `adr/`: architecture decision records. 0001 modular monolith, 0002 multi-tenancy, 0003 authentication and audit,
  0004 deployment. Add one per significant decision: `NNNN-title.md`.
- `api-notes.md`: API conventions and contracts the frontend relies on.
- `security.md`: OWASP Top 10 review, upload rules, request limits, secrets.
- Production runbook: `../infrastructure/environments/production/README.md`.
- Module diagrams: `mvn test` writes PlantUML diagrams of the module structure to `backend/target/spring-modulith-docs/`.
