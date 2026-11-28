#!/usr/bin/env bash
# DANGER: delete ALL RecipeHub data (database and uploaded images) and stop the containers.
# Use this to start over from an empty database. Your .env file is kept.
set -euo pipefail
cd "$(dirname "$0")/.."

echo "WARNING: this permanently deletes every user, recipe, review, comment and uploaded image."
echo "It cannot be undone. Run scripts/backup.sh first if you might want the data back."
read -r -p "Type DELETE to wipe all data: " answer
[ "$answer" = "DELETE" ] || { echo "Cancelled. Nothing was changed."; exit 1; }

docker compose down --volumes
echo "All data deleted. Run scripts/start.sh (or docker compose up --build -d) to start fresh."
