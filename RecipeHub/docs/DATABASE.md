# Database

## Engine

PostgreSQL 16 (Alpine), running as the `db` service in Docker Compose.

## Roles

| Role | Purpose | Privileges |
|---|---|---|
| `recipehub_owner` | Schema owner, runs Flyway migrations | Full DDL + DML on the `recipehub` database |
| `recipehub_app` | Application runtime role | SELECT, INSERT, UPDATE, DELETE on all tables and sequences; no CREATE, DROP or ALTER |

The `recipehub_app` role is created by `database/init/01-create-app-role.sh` on
first container start. The backend connects as `recipehub_app` by default (set via
`DB_APP_USER` and `DB_APP_PASSWORD` in `.env`).

This separation means that even a successful SQL injection through the application
cannot alter the schema or drop tables.

## Migrations

Flyway runs on application startup as the owner role. Migration files live in
`backend/src/main/resources/db/migration/` and follow the naming convention
`V{number}__{description}.sql`.

To add a migration: create the next numbered file, then restart the backend
(`docker compose up -d --build backend`).

## Schema overview

```
┌──────────────┐     ┌───────────────────┐     ┌──────────────┐
│    users     │     │     recipes       │     │  ingredients  │
│──────────────│     │───────────────────│     │──────────────│
│ id (PK)      │◄────│ author_id (FK)    │     │ id (PK)      │
│ email (UQ)   │     │ id (PK)           │────▶│ name (UQ)    │
│ display_name │     │ title             │     └──────────────┘
│ password_hash│     │ slug (UQ)         │           ▲
│ bio          │     │ description       │           │
│ avatar_url   │     │ servings          │  ┌────────────────┐
│ role         │     │ prep_minutes      │  │recipe_ingredients│
│ enabled      │     │ cook_minutes      │  │────────────────│
│ created_at   │     │ total_minutes     │  │ recipe_id (FK) │
│ updated_at   │     │ cuisine           │  │ ingredient_id  │
└──────────────┘     │ category          │  │ quantity       │
       │             │ difficulty        │  │ unit           │
       │             │ image_url         │  │ note           │
       │             │ status            │  │ sort_order     │
       │             │ ai_generated      │  └────────────────┘
       │             │ hidden            │
       │             │ hidden_reason     │
       │             │ avg_rating        │
       │             │ review_count      │
       │             │ published_at      │
       │             │ created_at        │
       │             │ updated_at        │
       │             └───────────────────┘
       │
       ├────────────────────────┐
       │                        │
┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│   reviews    │     │   comments   │     │  favorites   │
│──────────────│     │──────────────│     │──────────────│
│ id (PK)      │     │ id (PK)      │     │ user_id (FK) │
│ recipe_id    │     │ recipe_id    │     │ recipe_id(FK)│
│ user_id (FK) │     │ user_id (FK) │     │ created_at   │
│ rating       │     │ body         │     └──────────────┘
│ title        │     │ hidden       │
│ body         │     │ created_at   │
│ created_at   │     │ updated_at   │
│ updated_at   │     └──────────────┘
└──────────────┘

┌──────────────┐     ┌────────────────┐     ┌──────────────────┐
│   reports    │     │ notifications  │     │ refresh_tokens   │
│──────────────│     │────────────────│     │──────────────────│
│ id (PK)      │     │ id (PK)        │     │ id (PK)          │
│ reporter_id  │     │ user_id (FK)   │     │ user_id (FK)     │
│ target_type  │     │ type           │     │ token_hash (UQ)  │
│ target_id    │     │ message        │     │ family_id        │
│ reason       │     │ link           │     │ expires_at       │
│ details      │     │ read           │     │ revoked          │
│ status       │     │ created_at     │     │ created_at       │
│ resolved_by  │     └────────────────┘     └──────────────────┘
│ resolution   │
│ note         │
│ resolved_at  │
│ created_at   │
└──────────────┘
```

Additional tables:
- `recipe_dietary_tags` — join table for recipe ↔ dietary tag enum values
- `recipe_instructions` — ordered steps for each recipe

## Key constraints

- `users.email` is unique (case-insensitive at the application level).
- `recipes.slug` is unique.
- `reviews` has a unique constraint on `(recipe_id, user_id)` — one review per user
  per recipe.
- `favorites` has a composite primary key `(user_id, recipe_id)`.
- `refresh_tokens.token_hash` is unique; tokens are stored as SHA-256 hashes.
- `ingredients.name` is unique (normalised to lowercase, trimmed).
- `recipe_ingredients.sort_order` preserves the author's ingredient ordering.

## Indexes

The migrations create indexes on commonly queried columns:
- `recipes.author_id`, `recipes.status`, `recipes.cuisine`, `recipes.category`
- `reviews.recipe_id`, `comments.recipe_id`
- `notifications.user_id`
- `refresh_tokens.family_id` (for family revocation)
- Full-text search index on `recipes.title` and `recipes.description`

## Connecting directly

The database port is not published on the host. To connect:

```bash
docker compose exec db psql -U recipehub_owner -d recipehub
```

To inspect as the app role:

```bash
docker compose exec db psql -U recipehub_app -d recipehub
```

## Backups

See `scripts/backup.sh` (or `backup.ps1` on Windows). It uses `pg_dump` in custom
format inside the container, then copies the dump and uploaded images to
`backups/<timestamp>/`.

Restore with `scripts/restore.sh <dir>` — this is destructive and asks you to type
`RESTORE` to confirm.
