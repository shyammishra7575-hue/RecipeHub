# Security

## Authentication

### Passwords

- Hashed with BCrypt (cost factor 10).
- Policy: 8–72 characters, at least one uppercase letter, one lowercase letter, one
  digit and one special character.
- Validated on both client (Zod) and server (Bean Validation).

### Tokens

- **Access token** (`rh_access`): JWT, 15-minute lifetime, HttpOnly, SameSite=Lax,
  Path=/api. Signed with HMAC-SHA256 using `JWT_SECRET`.
- **Refresh token** (`rh_refresh`): opaque, 7-day lifetime, HttpOnly, SameSite=Lax,
  Path=/api/v1/auth. Stored as a SHA-256 hash in the database.
- **Refresh rotation**: every successful refresh issues a new pair. If a previously
  used refresh token is presented, the entire token family is revoked (all tokens
  sharing the same `family_id`).

The `JWT_SECRET` must be at least 32 characters. The application refuses to start
if the placeholder value `CHANGE_ME` is still set.

### CSRF

Double-submit cookie pattern:
1. The server sets a `XSRF-TOKEN` cookie (JS-readable) on login and CSRF endpoint.
2. The client reads the cookie and sends its value in the `X-XSRF-TOKEN` header.
3. The server compares the header to the cookie on every mutating request (POST, PUT,
   PATCH, DELETE).

### Session expiry

When the access token expires and the refresh fails (e.g. the family was revoked),
the frontend clears auth state and redirects to login.

## Authorization

- **Ownership**: users can only edit/delete their own recipes, reviews and comments.
  Attempts to modify another user's content return 403.
- **Admin role**: admins can delete any recipe (for moderation), hide/unhide recipes
  and comments with a reason, manage reports and user accounts.
- **Self-protection**: admins cannot change their own role or enabled status.
- **Draft visibility**: drafts are visible only to their author and admins.
- **Mass assignment protection**: protected fields (avgRating, reviewCount, hidden,
  author) are ignored in create/update payloads.

## Rate limiting

In-memory per-IP rate limits (requests per minute):

| Endpoint group | Limit |
|---|---|
| Authentication (login/register) | 10/min |
| Token refresh | 30/min |
| AI assistant | 10/min |
| Image upload | 20/min |

**Known limitation:** the rate limiter is per JVM instance. Behind multiple replicas,
the effective limit multiplies. Use a shared store (Redis) or gateway-level limiting
if you scale out.

## Database security

- The application connects as `recipehub_app`, a role with DML-only privileges
  (SELECT, INSERT, UPDATE, DELETE). It cannot CREATE, DROP or ALTER tables.
- Schema migrations run as `recipehub_owner` (the Flyway role) at startup only.
- Parameterised queries throughout (JPA/Hibernate) — no string concatenation in SQL.

## Image upload security

- File type validated by magic bytes, not file extension. Only JPEG, PNG and WebP are
  accepted.
- Maximum file size: 5 MB (enforced at the application level and by Nginx's
  `client_max_body_size 6m`).
- Files are stored with UUID filenames — the original filename is discarded.
- Images are served with `X-Content-Type-Options: nosniff`.
- SVG is explicitly rejected to prevent stored XSS.
- `imageUrl` in recipe payloads is validated to be a well-formed URL; `javascript:`
  URIs are rejected.

## HTTP security headers

Nginx adds the following headers to every response:

| Header | Value |
|---|---|
| Content-Security-Policy | `default-src 'self'; img-src 'self' data:; font-src 'self'; style-src 'self' 'unsafe-inline'; script-src 'self'; connect-src 'self'; frame-ancestors 'none'` |
| X-Frame-Options | DENY |
| X-Content-Type-Options | nosniff |
| Referrer-Policy | strict-origin-when-cross-origin |
| Permissions-Policy | camera=(), microphone=(), geolocation=() |

## AI security

- The `AI_API_KEY` is read only by the backend container. It is never sent to the
  browser, never logged, and never baked into a Docker image.
- AI requests are authenticated — anonymous users cannot call the AI endpoints.
- AI-generated content is always labelled with the engine that produced it.
- AI recipes are never published automatically. They are saved as private drafts only
  after the user explicitly confirms, and are flagged "AI-assisted".
- Every AI suggestion carries an allergy/nutrition disclaimer.
- If the AI provider is unavailable, the API returns 503. It never invents a fallback
  answer.

## Secrets management

- `.env` is in `.gitignore` and `.dockerignore`. It is never committed or baked into
  images.
- `scripts/start.sh` generates random secrets (48 characters) on first run and sets
  the file to mode 600.
- `.env.example` uses `CHANGE_ME` placeholders, never real values.

## CORS

`APP_CORS_ALLOWED_ORIGINS` must match the URL users browse to (e.g.
`http://localhost:3000`). The default is set in `.env.example`.

## Known limitations

1. **No email verification** — there is no email delivery, so accounts are not
   verified by email. Anyone can register with any email address.
2. **No password reset** — without email delivery, there is no self-service password
   reset flow.
3. **In-memory rate limiter** — see "Rate limiting" above.
4. **No HTTPS out of the box** — the Docker Compose setup serves HTTP. For production,
   put it behind a reverse proxy with TLS (see the README's "Going to production"
   section) and set `APP_COOKIE_SECURE=true`.
5. **Image storage on local volume** — uploaded images live on a single Docker volume.
   There is no object storage (S3) integration.
6. **The Claude provider was tested against a fake HTTP server** in integration tests,
   not against the live Anthropic API with a real key.
