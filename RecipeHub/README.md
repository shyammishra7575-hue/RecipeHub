# RecipeHub — Discover, Cook, and Share

RecipeHub is a full-stack recipe community: search recipes by name, cuisine or the ingredients you
already have, scale servings, save favorites, review and comment, publish your own recipes, and get
cooking ideas from an AI assistant that falls back to a deterministic matcher when no AI key is set.

| Layer | Technology |
|---|---|
| Frontend | React 19, Vite 7, TypeScript, Tailwind CSS 4, React Router 7, TanStack Query 5, React Hook Form + Zod, Lucide icons |
| Backend | Java 21, Spring Boot 3.5, Spring Web / Security / Data JPA, Bean Validation, JWT (jjwt), Actuator, springdoc OpenAPI |
| Database | PostgreSQL 16, Flyway migrations |
| AI | Anthropic Claude via the official Java SDK (optional), built-in rule-based assistant otherwise |
| Tests | JUnit 5, Mockito, Spring integration tests on Testcontainers PostgreSQL, Vitest + React Testing Library, shell/PowerShell smoke tests |
| Runtime | Docker Compose: PostgreSQL, Spring Boot API, Nginx serving the React build |

---

## Quick start (one command)

**Prerequisites:** [Docker Desktop](https://www.docker.com/products/docker-desktop/) (Windows, macOS) or
Docker Engine with the Compose v2 plugin (Linux). Nothing else: Java, Maven and Node run inside the build
containers. About 3 GB of free disk for images.

### macOS / Linux

```bash
cd RecipeHub
./scripts/start.sh
```

### Windows (PowerShell)

```powershell
cd RecipeHub
powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1
```

The start script creates `.env` from `.env.example` with **random secrets** on the first run (it never
overwrites an existing `.env`), runs `docker compose up --build -d`, and waits until the app is healthy.

Then open **http://localhost:3000**.

### Manual start (any OS)

```bash
cp .env.example .env          # Windows: copy .env.example .env
# edit .env and replace the three CHANGE_ME values with long random strings
docker compose up --build -d
```

The first build downloads dependencies and takes several minutes. Later starts take seconds.

### Demo accounts

With `APP_SEED_ENABLED=true` (the default in `.env.example`) the first start loads 5 users and 19
recipes (18 published, 1 draft) into an empty database. Password for all: `DemoPass123!`

| Email | Role |
|---|---|
| `admin@recipehub.local` | Admin (moderation dashboard) |
| `maria@recipehub.local` | User |
| `arjun@recipehub.local` | User |
| `aiko@recipehub.local` | User |
| `sam@recipehub.local` | User |

These credentials are public. Set `APP_SEED_ENABLED=false` for anything that is not a local demo.

### Stop, restart, view logs

```bash
docker compose stop            # stop, keep data
docker compose up -d           # start again
docker compose logs -f backend # follow API logs
docker compose ps              # health of each service
```

> **Destructive:** `docker compose down --volumes` (or `scripts/reset.sh` / `reset.ps1`, which ask you to
> type `DELETE` first) permanently deletes the database and every uploaded image.

---

## Features

- **Explore** with full-text search plus combinable filters: required ingredients, total time, dietary
  tags, category, cuisine, difficulty; four sort orders; filters live in the URL so results are shareable.
- **Recipe pages** with servings scaling (friendly fractions), ingredient checklist, print view, related
  recipes, ratings with histogram, reviews and comments.
- **Create / edit** with client and server validation, draft or publish, image upload, ingredient
  autocomplete, reorderable steps, optional nutrition labelled as the author's unverified estimate.
- **Accounts**: register, login, profile and avatar, change password, public profile pages.
- **My recipes, Favorites, Notifications** (reviews, comments, favorites, moderation actions).
- **AI Assistant**: suggestions from your ingredients, leftovers mode, personalized from favorites,
  ingredient substitutions. Every result is labelled with the engine that produced it and carries an
  allergy/nutrition disclaimer. AI recipes are only ever saved as **your private draft after you
  confirm**, flagged "AI-assisted"; nothing is published automatically.
- **Admin dashboard**: stats, report queue (dismiss / hide / delete), user management (enable/disable,
  roles), recipe visibility with a reason shown to the author.
- **States everywhere**: loading skeletons, empty states, error states with retry, 404, access denied.

---

## Configuration

All settings are environment variables in `.env` (see the comments in [`.env.example`](.env.example)).
The important ones:

| Variable | Purpose |
|---|---|
| `APP_PORT` | Host port of the web app (default 3000) |
| `POSTGRES_PASSWORD`, `DB_APP_PASSWORD` | Database owner (migrations) and runtime role passwords. **Required.** |
| `JWT_SECRET` | Signs access tokens. At least 32 characters. **Required.** The app refuses to start with the placeholder. |
| `APP_CORS_ALLOWED_ORIGINS` | Must equal the URL you browse to, e.g. `http://localhost:3000` |
| `APP_COOKIE_SECURE` | `true` when served over HTTPS |
| `APP_SEED_ENABLED` | Load demo data into an empty database |
| `AI_ENABLED`, `AI_API_KEY`, `AI_MODEL` | Turn on the Claude-backed assistant (see below) |
| `MAVEN_MIRROR_URL` | Optional Maven Central mirror for restricted networks |

After editing `.env`, apply it with `docker compose up -d` (add `--build` after code changes).

### Enabling the real AI assistant

```dotenv
AI_ENABLED=true
AI_API_KEY=sk-ant-...        # from https://console.anthropic.com/
AI_MODEL=claude-opus-5-5
```

The key is read only by the backend container. It is never sent to the browser, never logged, and never
baked into an image. If the provider fails or times out, the API returns a clear "unavailable" error
(HTTP 503) and the UI offers to match community recipes instead. It never invents a fallback answer.

With `AI_ENABLED=false` (default) the assistant ranks existing community recipes by ingredient overlap
and uses a built-in substitution table. It does not generate new recipes in that mode, and says so.

---

## URLs

| URL | What |
|---|---|
| http://localhost:3000 | Web app |
| http://localhost:3000/swagger-ui.html | Interactive API docs (disable with `APP_API_DOCS_ENABLED=false`) |
| http://localhost:3000/v3/api-docs | OpenAPI JSON |
| http://localhost:3000/healthz | Nginx health check |

The backend (8080) and PostgreSQL (5432) are deliberately **not** published on the host. To reach the
database for debugging: `docker compose exec db psql -U recipehub_owner -d recipehub`.

---

## Scripts

| macOS / Linux | Windows | What it does |
|---|---|---|
| `scripts/start.sh` | `scripts\start.ps1` | Create `.env` with random secrets (first run), build, start, wait for health |
| `scripts/smoke-test.sh` | `scripts\smoke-test.ps1` | End-to-end checks against the running app (creates and deletes a test recipe) |
| `scripts/backup.sh` | `scripts\backup.ps1` | Database dump + uploaded images into `backups/<timestamp>/` |
| `scripts/restore.sh <dir>` | `scripts\restore.ps1 <dir>` | **Replaces** all data with a backup. Asks you to type `RESTORE`. |
| `scripts/reset.sh` | `scripts\reset.ps1` | **Deletes** all data. Asks you to type `DELETE`. |

On Windows, if scripts are blocked, prefix with `powershell -ExecutionPolicy Bypass -File`.
Git Bash or WSL can run the `.sh` versions too.

---

## Running the tests

### Backend (needs JDK 21, Maven 3.9+, and a running Docker for Testcontainers)

```bash
cd backend
mvn test
```

83 tests: unit tests (JWT, password hashing, rate limiter, text normalisation, image type detection,
AI output mapping, rule-based matching) and integration tests against a real PostgreSQL container (auth
and refresh rotation, CSRF, recipes and ownership, search filters, community features, uploads,
migrations and DB constraints, rate limiting, AI fallback and provider errors via a local fake server).

### Frontend (needs Node 20.19+ or 22)

```bash
cd frontend
npm ci
npm test          # Vitest + React Testing Library (46 tests)
npm run build     # type-check and production build
```

### Smoke test against a running stack

```bash
./scripts/smoke-test.sh                     # or: .\scripts\smoke-test.ps1
./scripts/smoke-test.sh http://other-host:3000
```

---

## Local development without Docker for the app

Run PostgreSQL in Docker, the backend and frontend on your machine:

```bash
docker compose up -d db                                   # database only
cd backend
DB_APP_USER=recipehub_owner DB_APP_PASSWORD=<POSTGRES_PASSWORD from .env> \
JWT_SECRET=dev-only-secret-at-least-32-characters-long APP_SEED_ENABLED=true \
DB_PORT=5432 mvn spring-boot:run
```

The database port is not published by default; add `ports: ["5432:5432"]` under `db` in a
`docker-compose.override.yml` for this. Then in another terminal:

```bash
cd frontend
npm ci
npm run dev       # http://localhost:5173, proxies /api to http://localhost:8080
```

On Windows PowerShell set variables with `$env:JWT_SECRET="..."` before `mvn spring-boot:run`.

---

## Project structure

```
RecipeHub/
├── backend/                 Spring Boot API (Maven)
│   ├── src/main/java/com/recipehub/
│   │   ├── auth/ security/ config/   JWT cookies, CSRF, rate limiting, security config
│   │   ├── recipe/ meta/             recipes, search, slugs, ingredients, enums
│   │   ├── review/ comment/ favorite/ notification/ report/   community features
│   │   ├── admin/ user/ image/       moderation, profiles, secure uploads
│   │   ├── ai/                       provider interface, Claude provider, rule-based assistant
│   │   └── seed/                     optional demo data
│   ├── src/main/resources/db/migration/   Flyway SQL
│   └── Dockerfile
├── frontend/                React app (Vite)
│   ├── src/pages/ components/ features/ layouts/ api/ hooks/ utils/
│   ├── src/test/            Vitest suites
│   ├── nginx.conf
│   └── Dockerfile
├── database/init/           creates the least-privilege DB role on first start
├── docs/                    ARCHITECTURE, API, DATABASE, SECURITY, TROUBLESHOOTING
├── scripts/                 start, smoke test, backup, restore, reset (.sh and .ps1)
├── docker-compose.yml
├── .env.example
└── MANIFEST.md              file list and verification report
```

---

## Going to production

This package runs well as a single-host deployment. Before exposing it to the internet:

1. Put it behind HTTPS (a reverse proxy such as Caddy, Traefik or a cloud load balancer) and set
   `APP_COOKIE_SECURE=true` and `APP_CORS_ALLOWED_ORIGINS=https://your.domain`.
2. Set `APP_SEED_ENABLED=false` and use your own admin account (promote it from the admin dashboard
   or SQL, then demote or delete the seeded admin).
3. Consider `APP_API_DOCS_ENABLED=false`.
4. Schedule `scripts/backup.sh` and copy backups off the host.
5. Read [docs/SECURITY.md](docs/SECURITY.md), including its known limitations.

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [API reference](docs/API.md)
- [Database](docs/DATABASE.md)
- [Security](docs/SECURITY.md)
- [Troubleshooting](docs/TROUBLESHOOTING.md)

## Known limitations

- The rate limiter is in-memory and per instance. Behind several API replicas the effective limit
  multiplies; use a shared store (e.g. Redis) or a gateway limit if you scale out.
- Rule-based ingredient matching is substring based: "rice" also matches "rice vinegar".
- Seed recipe images are bundled SVG illustrations, not photographs.
- Uploaded images are stored on a Docker volume on one host; there is no object storage integration.
- No email delivery: there is no email verification or password-reset-by-email flow.
- The Claude provider was tested against a local fake HTTP server in the integration tests; it has not
  been exercised against the live Anthropic API with a real key in this package's verification.

## License

[MIT](LICENSE)
