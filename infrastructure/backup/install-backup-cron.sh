#!/usr/bin/env bash
# Installs the nightly backup (01:30 server time) in the current user's crontab, idempotently.
set -euo pipefail
SCRIPT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/backup-postgres.sh"
LOG="${BACKUP_LOG:-/var/log/school-backup.log}"
LINE="30 1 * * * $SCRIPT >> $LOG 2>&1"
( crontab -l 2>/dev/null | grep -vF "$SCRIPT" ; echo "$LINE" ) | crontab -
echo "Installed: $LINE"
