# Architecture

## High-level overview

RecipeHub is a three-tier web application packaged as Docker Compose services:

```
┌──────────────┐      ┌──────────────┐      ┌──────────────┐
│   Frontend   │      │   Backend    │      │  PostgreSQL  │
│  (Nginx +    │─────▶│  (Spring     │─────▶│     16       │
│   React SPA) │ /api │   Boot 3.5)  │ JDBC │              │
│  port 8080   │      │  port 8080   │      │  port 5432   │
└──────────────┘      └──────────────┘      └──────────────┘
       ▲                     ▲
       │ :3000               │ (not published)
    browser              internal only
```

Only the Nginx frontend is published on the host (default port 3000). The backend
and database are reachable only on the Docker network.

## Services

### Frontend (`frontend/`)

| Concern | Technology |
|---|---|
| Build | Vite 7, TypeScript, Tailwind CSS 4 |
| Runtime | React 19, React Router 7, TanStack Query 5 |
| Forms | React Hook Form + Zod validation |
| Icons | Lucide React |
| Serving | Nginx (unprivileged, Alpine) |

Nginx serves the production build as a single-page application with `try_files`
fallback, proxies `/api/*`, `/v3/api-docs` and `/swagger-ui*` to the backend, and
adds security headers (CSP, X-Frame-Options DENY, nosniff, Referrer-Policy,
Permissions-Policy).

### Backend (`backend/`)

| Concern | Technology |
|---|---|
| Framework | Spring Boot 3.5, Spring Web, Spring Security, Spring Data JPA |
| Auth | JWT access + refresh tokens in HttpOnly cookies, CSRF double-submit |
| Validation | Bean Validation (Jakarta), custom validators |
| Database | JPA/Hibernate on PostgreSQL 16, Flyway migrations |
| AI | Anthropic Java SDK (optional), rule-based fallback |
| Docs | springdoc-openapi (Swagger UI) |
| Monitoring | Spring Actuator (health, readiness) |

The backend is a stateless JSON API. All state lives in the database or on a
Docker volume (uploaded images).

### Database (`database/`)

PostgreSQL 16 (Alpine). An init script (`database/init/01-create-app-role.sh`)
creates a least-privilege application role (`recipehub_app`) that can SELECT,
INSERT, UPDATE and DELETE on application tables but cannot CREATE, DROP or ALTER
schema. Flyway migrations run as the owner role.

## Request flow

1. Browser hits `http://localhost:3000` → Nginx serves the React SPA.
2. React makes API calls to `/api/v1/*` → Nginx proxies to `backend:8080`.
3. Spring Security checks the `rh_access` cookie (JWT), CSRF header and rate limits.
4. The controller delegates to a service → JPA/Hibernate → PostgreSQL.
5. The response returns through the proxy to the browser.

## Authentication flow

```
POST /api/v1/auth/login
  ← Set-Cookie: rh_access (15 min, HttpOnly, SameSite=Lax, Path=/api)
  ← Set-Cookie: rh_refresh (7 days, HttpOnly, SameSite=Lax, Path=/api/v1/auth)
  ← Set-Cookie: XSRF-TOKEN (session, JS-readable)

Every API call:
  → Cookie: rh_access=…
  → X-XSRF-TOKEN: <value from XSRF-TOKEN cookie>

POST /api/v1/auth/refresh
  ← Rotated rh_access and rh_refresh
  (reuse of an old refresh token revokes the entire family)
```

## AI assistant

The AI subsystem has two engines:

1. **Claude provider** (`AI_ENABLED=true`): calls the Anthropic API with structured
   prompts. The API key is server-side only.
2. **Rule-based fallback** (default): ranks existing community recipes by ingredient
   overlap and uses a built-in substitution table. Does not generate new recipes.

Every AI response is labelled with the engine that produced it and carries an
allergy/nutrition disclaimer. AI-generated recipes are saved only as the user's
private draft after explicit confirmation, and are flagged "AI-assisted".

If the Claude provider fails or times out, the API returns HTTP 503. The frontend
offers the user a retry or a fallback to the rule-based engine.

## Image uploads

Uploaded images are validated by magic bytes (JPEG, PNG, WebP only — no SVG),
capped at 5 MB, stored with UUID filenames on a Docker volume, and served with
`X-Content-Type-Options: nosniff`. The upload endpoint is rate-limited.

## Folder structure

```
RecipeHub/
├── backend/                 Spring Boot API (Maven)
│   ├── src/main/java/com/recipehub/
│   │   ├── auth/            JWT, login, registration
│   │   ├── security/        filters, CSRF, rate limiting
│   │   ├── config/          Spring/JPA/OpenAPI configuration
│   │   ├── recipe/          recipes, search, slugs, ingredients
│   │   ├── meta/            categories, cuisines, dietary tags
│   │   ├── review/          ratings and reviews
│   │   ├── comment/         comments on recipes
│   │   ├── favorite/        favorites
│   │   ├── notification/    in-app notifications
│   │   ├── report/          content reports
│   │   ├── admin/           moderation dashboard API
│   │   ├── user/            profiles, avatars
│   │   ├── image/           secure upload/serve
│   │   ├── ai/              provider interface, Claude, rule-based
│   │   └── seed/            optional demo data
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── db/migration/    Flyway SQL files
│   └── Dockerfile           multi-stage (Maven build → JRE runtime)
├── frontend/
│   ├── src/
│   │   ├── pages/           route-level components
│   │   ├── components/      shared UI (Button, Dialog, Chip, etc.)
│   │   ├── features/        feature modules (auth, recipes, etc.)
│   │   ├── layouts/         MainLayout with navbar/footer
│   │   ├── api/             API client, typed endpoints
│   │   ├── hooks/           shared React hooks
│   │   ├── utils/           helpers (formatting, fractions, etc.)
│   │   └── test/            Vitest test suites and helpers
│   ├── nginx.conf
│   └── Dockerfile           multi-stage (Node build → Nginx)
├── database/init/           DB init scripts (app role creation)
├── docs/                    this documentation
├── scripts/                 start, smoke test, backup, restore, reset
├── docker-compose.yml
├── .env.example
└── MANIFEST.md
```

## Design decisions

| Decision | Rationale |
|---|---|
| HttpOnly cookies over localStorage | Immune to XSS token theft |
| Refresh token rotation with family revocation | Limits the blast radius of a stolen refresh token |
| Least-privilege DB role | The app cannot ALTER or DROP tables even if SQL-injected |
| Flyway over JPA auto-DDL | Repeatable, versioned schema changes |
| Nginx reverse proxy | One published port, security headers, static asset caching |
| Optional AI with deterministic fallback | The app is fully functional without an API key |
| UUID image filenames | Prevents path traversal and name collisions |
| Docker Compose only | Zero external dependencies for local development |
