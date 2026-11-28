# API Reference

Base URL: `http://localhost:3000/api/v1`

Interactive docs (when enabled): `http://localhost:3000/swagger-ui.html`

All request and response bodies are JSON (`application/json`) unless noted.
Authenticated endpoints require the `rh_access` cookie and a valid `X-XSRF-TOKEN`
header for mutating requests.

---

## Authentication

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/auth/register` | — | Create account |
| POST | `/auth/login` | — | Log in (sets cookies) |
| POST | `/auth/logout` | ✓ | Log out (clears cookies) |
| POST | `/auth/refresh` | cookie | Rotate tokens |
| GET | `/auth/me` | ✓ | Current user profile |
| GET | `/auth/csrf` | — | Get XSRF-TOKEN cookie |

### POST /auth/register

```json
{
  "displayName": "Alice",
  "email": "alice@example.com",
  "password": "MyStr0ng!Pass"
}
```

**Password rules:** 8–72 characters, at least one uppercase, one lowercase, one
digit, one special character.

**Response:** 201 with user object. Sets auth cookies.

**Errors:** 409 if the email is taken.

### POST /auth/login

```json
{
  "email": "alice@example.com",
  "password": "MyStr0ng!Pass"
}
```

**Response:** 200 with user object. Sets `rh_access`, `rh_refresh` and `XSRF-TOKEN`
cookies.

**Errors:** 401 on bad credentials. Rate-limited to 10 attempts per minute per IP.

### POST /auth/refresh

No body. The `rh_refresh` cookie is sent automatically. Returns fresh cookies.
Reuse of an old refresh token revokes the entire token family.

Rate-limited to 30 per minute.

---

## Recipes

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/recipes` | — | Search/list published recipes |
| POST | `/recipes` | ✓ | Create a recipe |
| GET | `/recipes/mine` | ✓ | Current user's recipes (all statuses) |
| GET | `/recipes/recommendations` | ✓ | Personalised recommendations |
| GET | `/recipes/slug/{slug}` | — | Get recipe by URL slug |
| GET | `/recipes/{id}` | — | Get recipe by ID |
| PUT | `/recipes/{id}` | ✓ | Full update (owner only) |
| PATCH | `/recipes/{id}` | ✓ | Partial update (owner only) |
| DELETE | `/recipes/{id}` | ✓ | Delete (owner or admin) |
| POST | `/recipes/{id}/publish` | ✓ | Publish a draft (owner only) |
| POST | `/recipes/{id}/unpublish` | ✓ | Unpublish (owner only) |
| GET | `/recipes/{id}/related` | — | Related recipes |

### GET /recipes (search)

Query parameters:

| Parameter | Type | Description |
|---|---|---|
| `q` | string | Full-text search on title and description |
| `ingredients` | string[] | Required ingredients (comma-separated) |
| `cuisine` | enum | ITALIAN, MEXICAN, JAPANESE, INDIAN, CHINESE, THAI, FRENCH, MEDITERRANEAN, AMERICAN, KOREAN, MIDDLE_EASTERN, OTHER |
| `category` | enum | BREAKFAST, LUNCH, DINNER, APPETIZER, DESSERT, SNACK, BEVERAGE, SIDE_DISH, SOUP, SALAD, OTHER |
| `diet` | string[] | Dietary tags (comma-separated): VEGETARIAN, VEGAN, GLUTEN_FREE, DAIRY_FREE, NUT_FREE, LOW_CARB, KETO, PALEO |
| `difficulty` | enum | EASY, MEDIUM, HARD |
| `maxMinutes` | int | Maximum total time (1–2880) |
| `sort` | enum | NEWEST (default), RATING, QUICK, TITLE |
| `page` | int | Page number (0–10000) |
| `size` | int | Page size (1–50, default 12) |

**Response:** paginated list with `content`, `totalElements`, `totalPages`, `page`,
`size`.

### POST /recipes

```json
{
  "title": "Tomato Spaghetti",
  "description": "A classic Italian pasta dish.",
  "servings": 4,
  "prepMinutes": 10,
  "cookMinutes": 20,
  "cuisine": "ITALIAN",
  "category": "DINNER",
  "difficulty": "EASY",
  "dietaryTags": ["VEGETARIAN"],
  "ingredients": [
    { "name": "spaghetti", "quantity": 400, "unit": "g" },
    { "name": "tomatoes", "quantity": 6 }
  ],
  "instructions": [
    "Boil the spaghetti according to package directions.",
    "Dice tomatoes and simmer into a sauce."
  ],
  "imageUrl": "/images/abc123.jpg",
  "status": "PUBLISHED"
}
```

**Validation:**
- `title`: 2–120 characters
- `description`: 10–2000 characters
- `servings`: 1–100
- `prepMinutes`, `cookMinutes`: 0–1440
- `ingredients`: 1–50, no duplicates (case-insensitive after trimming)
- `instructions`: 1–50 steps
- `imageUrl`: optional, must be a valid URL (http/https or relative path)
- `status`: DRAFT or PUBLISHED (default PUBLISHED)

**Response:** 201 with full recipe object including computed fields (`slug`,
`totalMinutes`, `author`, `canEdit`).

---

## Favorites

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/favorites` | ✓ | List current user's favorites (paginated) |
| PUT | `/recipes/{id}/favorite` | ✓ | Add to favorites |
| DELETE | `/recipes/{id}/favorite` | ✓ | Remove from favorites |

---

## Reviews

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/recipes/{id}/reviews` | — | List reviews (paginated) |
| POST | `/recipes/{id}/reviews` | ✓ | Submit a review (one per user per recipe) |
| PUT | `/reviews/{id}` | ✓ | Update own review |
| DELETE | `/reviews/{id}` | ✓ | Delete own review |
| GET | `/recipes/{id}/reviews/stats` | — | Rating histogram and average |

### POST /recipes/{id}/reviews

```json
{
  "rating": 5,
  "title": "Delicious!",
  "body": "My family loved this recipe."
}
```

`rating`: 1–5 (required). `title`: optional, max 120 chars. `body`: optional, max
2000 chars.

---

## Comments

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/recipes/{id}/comments` | — | List comments (paginated) |
| POST | `/recipes/{id}/comments` | ✓ | Post a comment |
| PUT | `/comments/{id}` | ✓ | Edit own comment |
| DELETE | `/comments/{id}` | ✓ | Delete own comment |

---

## Notifications

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/notifications` | ✓ | List notifications (paginated) |
| GET | `/notifications/unread-count` | ✓ | Count of unread notifications |
| POST | `/notifications/{id}/read` | ✓ | Mark one as read |
| POST | `/notifications/read-all` | ✓ | Mark all as read |

Notification types: REVIEW, COMMENT, FAVORITE, MODERATION.

---

## Reports

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/reports` | ✓ | Report a recipe, review, or comment |

```json
{
  "targetType": "RECIPE",
  "targetId": 42,
  "reason": "SPAM",
  "details": "This is clearly spam."
}
```

Reasons: SPAM, INAPPROPRIATE, COPYRIGHT, MISLEADING, OTHER.

---

## Users

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/users/me` | ✓ | Current user profile |
| PUT | `/users/me` | ✓ | Update profile (displayName, bio, avatarUrl) |
| PUT | `/users/me/password` | ✓ | Change password |
| GET | `/users/{id}` | — | Public profile |
| GET | `/users/{id}/recipes` | — | User's published recipes |

---

## Images

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/images` | ✓ | Upload an image (multipart/form-data) |
| GET | `/images/{filename}` | — | Serve an uploaded image |

Upload accepts JPEG, PNG, WebP (validated by magic bytes, not extension). Max 5 MB.
Rate-limited to 20 per minute. Returns the image URL.

---

## AI Assistant

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/ai/status` | — | Engine status (enabled, model name) |
| POST | `/ai/suggestions` | ✓ | Get recipe suggestions |
| POST | `/ai/substitutions` | ✓ | Get ingredient substitutions |

### POST /ai/suggestions

```json
{
  "ingredients": ["chicken", "rice", "broccoli"],
  "mode": "INGREDIENTS",
  "maxMinutes": 30,
  "cuisine": "CHINESE",
  "difficulty": "EASY",
  "servings": 4,
  "dietaryTags": ["GLUTEN_FREE"],
  "notes": "Something quick for a weeknight"
}
```

Modes: INGREDIENTS, LEFTOVERS, PERSONALIZED.

Rate-limited to 10 per minute. Returns 503 if the AI provider is unavailable.
Every response includes an `engine` field ("CLAUDE" or "RULE_BASED") and a
`disclaimer` string.

---

## Metadata

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/meta/categories` | — | All category enums |
| GET | `/meta/ingredients?prefix=` | — | Ingredient name autocomplete |
| GET | `/meta/options` | — | All filter options (cuisines, categories, etc.) |

---

## Admin

All admin endpoints require the ADMIN role.

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/admin/stats` | admin | Dashboard statistics |
| GET | `/admin/reports` | admin | List reports (filterable by status) |
| POST | `/admin/reports/{id}/resolve` | admin | Resolve a report (DISMISS, HIDE_CONTENT, DELETE_CONTENT) |
| GET | `/admin/users` | admin | List users (searchable) |
| PATCH | `/admin/users/{id}` | admin | Update user role or enabled status |
| GET | `/admin/recipes` | admin | List recipes (includes hidden) |
| PATCH | `/admin/recipes/{id}/visibility` | admin | Hide/unhide with reason |
| PATCH | `/admin/comments/{id}/visibility` | admin | Hide/unhide a comment |

**Note:** Admins cannot change their own role or enabled status.

---

## Error format

All errors return a consistent JSON shape:

```json
{
  "status": 400,
  "message": "Validation failed",
  "fieldErrors": [
    { "field": "title", "message": "must be between 2 and 120 characters" }
  ]
}
```

`fieldErrors` is present only for validation errors (400). Common status codes:
400 (validation), 401 (unauthenticated), 403 (forbidden), 404 (not found),
409 (conflict), 413 (file too large), 415 (unsupported media type), 429 (rate
limited), 503 (AI unavailable).
