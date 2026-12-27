# staging environment

Staging is a second copy of production on its own server and domain (e.g. `staging.shule.example.co.tz`):
same `docker-compose.prod.yml`, same runbook (`../production/README.md`), its own `.env` and secrets.
Differences: `SWAGGER_ENABLED=true` (warning only), the payment aggregator's sandbox URL and keys, an SMS provider
sandbox or `SMS_PROVIDER=console` (warning only), and a separate GitHub environment (`staging`) if you deploy to it
from the Deploy workflow. Never copy production data to staging without removing personal data first.
