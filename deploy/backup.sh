#!/bin/sh
# Daily backup of the database, product pictures and return evidence. Keeps 14 days.
# Set OFFSITE_REMOTE (an rclone destination such as b2:my-bucket/shop) to also copy each backup off this server.
# Run from the project folder. Add to cron:  0 3 * * *  cd /opt/shop && ./deploy/backup.sh
set -eu
DIR="${BACKUP_DIR:-/var/backups/shop}"
STAMP=$(date +%F)
C="docker compose -f docker-compose.prod.yml"
mkdir -p "$DIR"
$C exec -T postgres pg_dump -U shop -d shop --no-owner | gzip > "$DIR/db-$STAMP.sql.gz"
$C exec -T backend tar -C /data -czf - uploads private > "$DIR/files-$STAMP.tar.gz"
find "$DIR" -name 'db-*.sql.gz' -mtime +14 -delete
find "$DIR" -name 'files-*.tar.gz' -mtime +14 -delete
echo "Backup written to $DIR ($STAMP)"

# R-20: a backup that stays on the same server is lost with the server, so copy it elsewhere too
if [ -n "${OFFSITE_REMOTE:-}" ]; then
  if ! command -v rclone >/dev/null 2>&1; then
    echo "OFFSITE_REMOTE is set but rclone is not installed: the backup is NOT off-site" >&2
    exit 1
  fi
  rclone copy "$DIR/db-$STAMP.sql.gz" "$OFFSITE_REMOTE" --quiet
  rclone copy "$DIR/files-$STAMP.tar.gz" "$OFFSITE_REMOTE" --quiet
  rclone delete "$OFFSITE_REMOTE" --min-age 30d --quiet
  echo "Copied to $OFFSITE_REMOTE"
else
  echo "Note: OFFSITE_REMOTE is not set, so this backup exists only on this server" >&2
fi
