# development environment

Copy `.env.example` from the repository root to `.env` on the development host and fill in the values.

Development defaults: `SPRING_PROFILES_ACTIVE=dev`, `STORAGE_PROVIDER=local`, Swagger UI enabled at
http://localhost:8080/swagger-ui. Start dependencies only: `docker compose up -d postgres redis minio`.
