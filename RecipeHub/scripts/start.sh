#!/usr/bin/env bash
# Start RecipeHub with Docker Compose (macOS / Linux / WSL / Git Bash).
# First run: creates .env from .env.example with strong random secrets. Existing .env files are never overwritten.
set -euo pipefail
cd "$(dirname "$0")/.."

command -v docker >/dev/null 2>&1 || { echo "Docker is not installed. See README > Prerequisites." >&2; exit 1; }
docker info >/dev/null 2>&1 || { echo "Docker is installed but not running. Start Docker Desktop (or the docker service) and retry." >&2; exit 1; }
docker compose version >/dev/null 2>&1 || { echo "Docker Compose v2 is required ('docker compose', not 'docker-compose')." >&2; exit 1; }

random_secret() {
  if command -v openssl >/dev/null 2>&1; then openssl rand -base64 48 | tr -d '\n/+=' | cut -c1-48
  else LC_ALL=C tr -dc 'A-Za-z0-9' </dev/urandom | head -c 48; fi
}

if [ ! -f .env ]; then
  echo "Creating .env with random secrets..."
  cp .env.example .env
  for key in POSTGRES_PASSWORD DB_APP_PASSWORD JWT_SECRET; do
    value="$(random_secret)"
    # Portable in-place edit (GNU and BSD sed differ on -i).
    sed "s|^${key}=CHANGE_ME\$|${key}=${value}|" .env > .env.tmp && mv .env.tmp .env
  done
  chmod 600 .env
fi

if grep -qE '^(POSTGRES_PASSWORD|DB_APP_PASSWORD|JWT_SECRET)=CHANGE_ME$' .env; then
  echo "Your .env still contains CHANGE_ME placeholders. Replace them, or delete .env to regenerate it." >&2
  exit 1
fi

port="$(grep -E '^APP_PORT=' .env | cut -d= -f2 || true)"; port="${port:-3000}"

echo "Building and starting containers (the first build downloads dependencies and can take several minutes)..."
docker compose up --build -d

echo "Waiting for the app to become healthy..."
for _ in $(seq 1 90); do
  status="$(docker inspect -f '{{.State.Health.Status}}' "$(docker compose ps -q frontend)" 2>/dev/null || echo starting)"
  if [ "$status" = "healthy" ]; then
    echo
    echo "RecipeHub is running: http://localhost:${port}"
    if grep -q '^APP_SEED_ENABLED=true' .env; then
      echo "Demo login: maria@recipehub.local / $(grep -E '^APP_SEED_DEMO_PASSWORD=' .env | cut -d= -f2-)  (admin: admin@recipehub.local)"
    fi
    exit 0
  fi
  sleep 2
done
echo "The app did not become healthy in time. Check: docker compose ps   and   docker compose logs backend" >&2
exit 1
