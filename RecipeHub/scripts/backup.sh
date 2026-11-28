#!/usr/bin/env bash
# Back up the RecipeHub database and uploaded images into ./backups/<timestamp>/.
# Safe to run while the app is up (pg_dump takes a consistent snapshot). Requires the stack to be running.
set -euo pipefail
cd "$(dirname "$0")/.."

stamp="$(date +%Y%m%d-%H%M%S)"
dest="backups/$stamp"
mkdir -p "$dest"

echo "Dumping database..."
docker compose exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --format=custom --file=/tmp/recipehub.dump'
docker compose cp db:/tmp/recipehub.dump "$dest/recipehub.dump"
docker compose exec -T db rm -f /tmp/recipehub.dump

echo "Copying uploaded images..."
docker compose cp backend:/app/data/uploads "$dest/uploads"

echo "Backup written to $dest"
echo "Keep backups somewhere safe: they contain user accounts (password hashes) and email addresses."
