#!/bin/sh
# Checks backup.sh with stand-in docker and rclone commands: the local files are written, and the off-site copy is made
# (or the script fails) as it should. No real Docker or cloud needed.
set -eu
ROOT=$(cd "$(dirname "$0")/.." && pwd)
T=$(mktemp -d)
mkdir "$T/bin" "$T/out" "$T/remote"
cat > "$T/bin/docker" <<'X'
#!/bin/sh
echo "fake-data"
X
cat > "$T/bin/rclone" <<'X'
#!/bin/sh
# rclone copy <file> <dest>  /  rclone delete <dest> ...
if [ "$1" = "copy" ]; then cp "$2" "$REMOTE_DIR/"; fi
exit 0
X
chmod +x "$T/bin/docker" "$T/bin/rclone"
export REMOTE_DIR="$T/remote" BACKUP_DIR="$T/out"
cd "$ROOT"

# 1. with OFFSITE_REMOTE: files appear locally and in the remote
PATH="$T/bin:$PATH" OFFSITE_REMOTE="fake:shop" sh deploy/backup.sh >/dev/null
[ "$(ls "$T/remote" | wc -l)" -eq 2 ] || { echo "FAIL: expected 2 off-site files"; exit 1; }
[ "$(ls "$T/out" | wc -l)" -eq 2 ] || { echo "FAIL: expected 2 local files"; exit 1; }

# 2. OFFSITE_REMOTE set but no rclone: must fail loudly, not pretend
rm "$T/bin/rclone"
if PATH="$T/bin:/usr/bin:/bin" OFFSITE_REMOTE="fake:shop" sh deploy/backup.sh >/dev/null 2>&1; then
  if command -v rclone >/dev/null 2>&1; then echo "SKIP: rclone exists on this machine"; else echo "FAIL: should have failed without rclone"; exit 1; fi
fi
echo "backup.sh OK"
