#!/bin/sh
# Daily backup of the database, product pictures and return evidence. Keeps 14 days.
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
