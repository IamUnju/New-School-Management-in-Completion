#!/usr/bin/env bash
# Registers a demo school through the API (Baby Class to Form 6, streams A/B, year with two terms,
# all classes generated) and prints the administrator's sign-in details.
#
# Usage: scripts/seed-demo-school.sh [API_BASE] [SUPERADMIN_USER] [SUPERADMIN_PASSWORD]
#   defaults: http://localhost/api/v1  superadmin  ChangeMe2026 (dev default)
set -euo pipefail

API="${1:-${API_BASE:-http://localhost/api/v1}}"
SUPER_USER="${2:-superadmin}"
SUPER_PASS="${3:-${BOOTSTRAP_SUPERADMIN_PASSWORD:-ChangeMe2026}}"
YEAR="$(date +%Y)"
CODE="DEMO$(( RANDOM % 900 + 100 ))"
ADMIN_USER="admin.$(echo "$CODE" | tr '[:upper:]' '[:lower:]')"
ADMIN_PASS="Demo${YEAR}pass"

json() { python3 -I -c "import json,sys; d=json.load(sys.stdin); print(eval(sys.argv[1], {'d': d}))" "$1"; }
post() { curl -fsS -X POST "$API$1" -H 'Content-Type: application/json' ${3:+-H "Authorization: Bearer $3"} -d "$2"; }

echo "==> Signing in as $SUPER_USER at $API"
SUPER_TOKEN="$(post /auth/login "{\"identifier\":\"$SUPER_USER\",\"password\":\"$SUPER_PASS\"}" | json "d['data']['accessToken']")"

echo "==> Registering school $CODE"
post /platform/schools "{
  \"schoolCode\": \"$CODE\",
  \"school\": {\"name\": \"Demo Academy $CODE\", \"schoolType\": \"PRIVATE\", \"phone\": \"0754000000\", \"address\": \"Dar es Salaam\"},
  \"currencyCode\": \"TZS\",
  \"educationLevels\": [\"PRE_PRIMARY\", \"PRIMARY\", \"O_LEVEL\", \"A_LEVEL\"],
  \"streams\": [\"A\", \"B\"],
  \"academicYear\": {\"name\": \"$YEAR\", \"startDate\": \"$YEAR-01-08\", \"endDate\": \"$YEAR-12-05\"},
  \"terms\": [
    {\"name\": \"Term 1\", \"termNumber\": 1, \"startDate\": \"$YEAR-01-08\", \"endDate\": \"$YEAR-06-06\"},
    {\"name\": \"Term 2\", \"termNumber\": 2, \"startDate\": \"$YEAR-07-07\", \"endDate\": \"$YEAR-12-05\"}
  ],
  \"administrator\": {\"username\": \"$ADMIN_USER\", \"firstName\": \"Demo\", \"lastName\": \"Administrator\", \"password\": \"$ADMIN_PASS\"}
}" "$SUPER_TOKEN" > /dev/null

ADMIN_TOKEN="$(post /auth/login "{\"identifier\":\"$ADMIN_USER\",\"password\":\"$ADMIN_PASS\"}" | json "d['data']['accessToken']")"
YEAR_ID="$(curl -fsS "$API/core/academic-years" -H "Authorization: Bearer $ADMIN_TOKEN" | json "d['data'][0]['id']")"
CLASSES="$(post /core/classes/generate "{\"academicYearId\":\"$YEAR_ID\"}" "$ADMIN_TOKEN" | json "len(d['data'])")"

echo "==> Done: $CLASSES classes created"
echo "    School code : $CODE"
echo "    Sign in as  : $ADMIN_USER / $ADMIN_PASS"
