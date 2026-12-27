# Monitoring

The API exposes Micrometer metrics at `/actuator/prometheus`, protected by HTTP Basic credentials
(`METRICS_USERNAME` / `METRICS_PASSWORD`; closed while the password is empty). nginx does not publish it: scrape it
inside the Docker network.

Example Prometheus job (Prometheus running as an extra service in the same compose project):
```yaml
scrape_configs:
  - job_name: school-api
    metrics_path: /actuator/prometheus
    scheme: http
    basic_auth:
      username: prometheus
      password_file: /etc/prometheus/metrics_password   # same value as METRICS_PASSWORD
    static_configs:
      - targets: ["api:8080"]
```

Useful series: `http_server_requests_seconds_count{status=~"5.."}` (errors), `http_server_requests_seconds` (latency),
`hikaricp_connections_active`, `jvm_memory_used_bytes`, `process_cpu_usage`, `executor_*` (async pool).

Suggested alerts: API readiness down for 2 minutes; 5xx above 1 % for 10 minutes; p95 latency above 2 s; Hikari pool
exhausted; disk above 80 %; newest file in `backups/` older than 26 hours; certificate expiring in under 14 days
(`certbot certificates`). Grafana dashboards 4701 (JVM Micrometer) and 12900 (Spring Boot) work with these metrics.
