# Troubleshooting

## Docker won't start

**"Cannot connect to the Docker daemon"**

Docker Desktop (or Docker Engine) is not running. Start it and try again.

**Port 3000 is already in use**

Change `APP_PORT` in `.env` to a free port (e.g. 3001) and restart:

```bash
docker compose up -d
```

**"variable is not set" errors on `docker compose up`**

You haven't created `.env`. Run `scripts/start.sh` (or `start.ps1`) to generate it
automatically, or copy `.env.example` manually:

```bash
cp .env.example .env
# Edit .env and replace the three CHANGE_ME values
```

## Backend won't start

**"JWT secret must be at least 32 characters" / app exits immediately**

`JWT_SECRET` in `.env` is still the placeholder `CHANGE_ME` or is shorter than 32
characters. Replace it with a long random string. The start scripts generate one
automatically on first run.

**"Connection refused" to the database**

The `db` service may not be ready yet. Check its health:

```bash
docker compose ps
docker compose logs db
```

Wait until `db` shows `healthy`, then restart the backend:

```bash
docker compose restart backend
```

## Frontend shows a blank page

Open the browser console (F12 → Console). Common causes:

- **CORS error**: `APP_CORS_ALLOWED_ORIGINS` in `.env` doesn't match the URL in the
  address bar. It must be exactly `http://localhost:3000` (or whatever port you're
  using), with no trailing slash.
- **API unreachable**: the backend hasn't started yet. Check `docker compose ps` and
  `docker compose logs backend`.

## "CSRF token mismatch" / 403 on login

- Make sure you're accessing the app through the Nginx frontend
  (`http://localhost:3000`), not directly on port 8080.
- Clear cookies for localhost and reload.
- If using a custom domain, set `APP_CORS_ALLOWED_ORIGINS` to match it exactly.

## Uploaded image returns 404 or 415

- **404**: the `uploads` volume may have been deleted. Images stored before a
  `docker compose down --volumes` are gone.
- **415 Unsupported Media Type**: the file isn't a valid JPEG, PNG or WebP. The
  backend checks magic bytes, not the file extension. Renamed files or SVGs will be
  rejected.
- **413 Request Entity Too Large**: the file exceeds 5 MB. Resize it before
  uploading.

## AI assistant says "unavailable"

With `AI_ENABLED=true`:

- Verify `AI_API_KEY` is set in `.env` and is a valid Anthropic key.
- Check the backend logs: `docker compose logs -f backend | grep -i ai`.
- The Anthropic API may be down. The app returns 503 and the frontend offers to fall
  back to rule-based matching.

With `AI_ENABLED=false` (default):

- This is expected. The rule-based engine matches existing community recipes by
  ingredient overlap. It cannot generate new recipes. The status badge shows "AI model
  off: ingredient matching only".

## Tests fail

### Backend

```bash
cd backend
mvn test
```

- Requires JDK 21 and Maven 3.9+.
- Requires Docker running (Testcontainers starts a PostgreSQL container).
- If Testcontainers can't connect to Docker, check that your user is in the `docker`
  group or Docker Desktop is running.

### Frontend

```bash
cd frontend
npm ci
npm test
```

- Requires Node 20.19+ or 22.
- If `npm ci` fails, delete `node_modules` and try again.

## Smoke test fails

```bash
./scripts/smoke-test.sh
```

- The stack must be running (`docker compose ps` should show all 3 services healthy).
- The smoke test creates and deletes a test recipe. If a previous run was interrupted,
  a stale test user/recipe may remain. Reset with `scripts/reset.sh` and re-seed.

## Database issues

**Connect to the database:**

```bash
docker compose exec db psql -U recipehub_owner -d recipehub
```

**Check table sizes:**

```sql
SELECT relname, n_live_tup FROM pg_stat_user_tables ORDER BY n_live_tup DESC;
```

**Flyway migration failed:**

Check the `flyway_schema_history` table:

```sql
SELECT * FROM flyway_schema_history WHERE success = false;
```

Fix the migration SQL and restart. If the migration is partially applied, you may
need to manually clean up and delete the failed row from `flyway_schema_history`.

## Backup/restore issues

**"RESTORE" confirmation rejected:**

Type the word `RESTORE` in uppercase, exactly. The script is case-sensitive.

**Restore fails with permission errors:**

The restore script runs `pg_restore` inside the running database container. If the
`db` service is down, start it first:

```bash
docker compose up -d db
docker compose exec db pg_isready
```

## Performance

- The first Docker build downloads all Maven and npm dependencies and takes several
  minutes. Subsequent builds use Docker layer caching and are much faster.
- If the frontend feels slow in development (`npm run dev`), ensure you're not running
  the production build simultaneously.
- The in-memory rate limiter can cause 429 errors during rapid testing. Wait a minute
  or restart the backend to reset the counters.

## Getting more help

- Check the container logs: `docker compose logs -f <service>` (service is `db`,
  `backend` or `frontend`).
- Interactive API docs: `http://localhost:3000/swagger-ui.html`.
- Health endpoints: `http://localhost:3000/healthz` (Nginx),
  `docker compose exec backend wget -qO- http://localhost:8080/actuator/health`.
