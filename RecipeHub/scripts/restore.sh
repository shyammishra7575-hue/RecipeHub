#!/usr/bin/env bash
# Restore a backup made by backup.sh.  Usage: ./scripts/restore.sh backups/<timestamp>
#
# WARNING: this REPLACES the current database and uploaded images with the backup's contents.
# Everything created since that backup (users, recipes, reviews, images) is permanently lost.
set -euo pipefail
cd "$(dirname "$0")/.."

src="${1:-}"
if [ -z "$src" ] || [ ! -f "$src/recipehub.dump" ]; then
  echo "Usage: $0 backups/<timestamp>   (folder must contain recipehub.dump)" >&2
  ls -1d backups/*/ 2>/dev/null | sed 's/^/  available: /' >&2 || true
  exit 1
fi

echo "WARNING: this will REPLACE all current RecipeHub data with the backup in '$src'."
echo "Data created after that backup will be permanently lost. Consider running scripts/backup.sh first."
read -r -p "Type RESTORE to continue: " answer
[ "$answer" = "RESTORE" ] || { echo "Cancelled. Nothing was changed."; exit 1; }

echo "Stopping the API so nothing writes during the restore..."
docker compose stop backend frontend
docker compose up -d db

docker compose cp "$src/recipehub.dump" db:/tmp/recipehub.dump
echo "Restoring database..."
docker compose exec -T db sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists --no-owner --role="$POSTGRES_USER" /tmp/recipehub.dump && rm -f /tmp/recipehub.dump'

if [ -d "$src/uploads" ]; then
  echo "Restoring uploaded images..."
  docker compose cp "$src/uploads/." backend:/app/data/uploads/
fi

docker compose up -d
echo "Restore complete. The app is starting again at http://localhost:$(grep -E '^APP_PORT=' .env 2>/dev/null | cut -d= -f2 || echo 3000)"
