#!/bin/sh
# Renders the site configuration for ${DOMAIN}, then runs nginx in the foreground and reloads it every 6 hours so
# certificates renewed by the certbot container are picked up without downtime.
set -eu
: "${DOMAIN:?DOMAIN must be set}"
envsubst '${DOMAIN}' < /etc/nginx/templates/site.conf.template > /etc/nginx/conf.d/default.conf
nginx -t
( while :; do sleep 6h; nginx -s reload; done ) &
exec nginx -g 'daemon off;'
