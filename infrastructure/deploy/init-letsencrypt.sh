#!/usr/bin/env bash
# First HTTPS certificate for ${DOMAIN} (run once on a new server, after DNS points to it and ports 80/443 are open).
# nginx cannot start without a certificate, so: a temporary self-signed one → start nginx → ask Let's Encrypt over
# HTTP-01 (webroot) → replace it → reload. Renewal afterwards is automatic (certbot container + nginx reload).
#
#   infrastructure/deploy/init-letsencrypt.sh            # real certificate
#   STAGING=1 infrastructure/deploy/init-letsencrypt.sh  # Let's Encrypt staging (for trial runs; avoids rate limits)
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$PROJECT_DIR"
set -a; source .env; set +a
: "${DOMAIN:?set DOMAIN in .env}"
: "${LETSENCRYPT_EMAIL:?set LETSENCRYPT_EMAIL in .env}"
COMPOSE=(docker compose -f docker-compose.prod.yml)
LIVE="/etc/letsencrypt/live/$DOMAIN"

if "${COMPOSE[@]}" run --rm --entrypoint sh certbot -c "test -f $LIVE/fullchain.pem && ! test -f $LIVE/.dummy"; then
  echo "A certificate for $DOMAIN already exists; renewal is automatic. Nothing to do."
  exit 0
fi

echo "==> Temporary self-signed certificate for $DOMAIN"
"${COMPOSE[@]}" run --rm --entrypoint sh certbot -c "mkdir -p $LIVE && \
  openssl req -x509 -nodes -newkey rsa:2048 -days 1 -subj /CN=$DOMAIN -keyout $LIVE/privkey.pem -out $LIVE/fullchain.pem && \
  touch $LIVE/.dummy"

echo "==> Starting the stack"
"${COMPOSE[@]}" up -d --wait

echo "==> Requesting the Let's Encrypt certificate"
"${COMPOSE[@]}" run --rm --entrypoint sh certbot -c "rm -rf /etc/letsencrypt/live/$DOMAIN /etc/letsencrypt/archive/$DOMAIN \
  /etc/letsencrypt/renewal/$DOMAIN.conf"
"${COMPOSE[@]}" run --rm --entrypoint certbot certbot certonly --webroot -w /var/www/certbot \
  -d "$DOMAIN" --email "$LETSENCRYPT_EMAIL" --agree-tos --no-eff-email --rsa-key-size 4096 \
  ${STAGING:+--staging} --non-interactive

echo "==> Reloading nginx"
"${COMPOSE[@]}" exec nginx nginx -s reload
echo "Done: https://$DOMAIN"
