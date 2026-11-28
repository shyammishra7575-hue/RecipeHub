# RecipeHub — MANIFEST

233 files in the release archive.

## File listing

```
RecipeHub/
├── .dockerignore
├── .env.example
├── .gitattributes
├── .gitignore
├── LICENSE
├── MANIFEST.md
├── README.md
├── backend/
│   ├── .dockerignore
│   ├── Dockerfile
│   ├── pom.xml
│   ├── src/main/java/com/recipehub/
│   │   ├── RecipeHubApplication.java
│   │   ├── admin/                  AdminController, AdminService
│   │   ├── ai/                     AiController, AiService, AiProvider, AnthropicAiProvider,
│   │   │                           RuleBasedAssistant, SubstitutionCatalog, LlmSchemas,
│   │   │                           AiOutputMapper, AiDtos, AiUnavailableException
│   │   ├── auth/                   AuthController, AuthService, AuthDtos, RefreshToken,
│   │   │                           RefreshTokenRepository, CookieClearingException
│   │   ├── comment/                Comment, CommentController, CommentRepository, CommentService
│   │   ├── common/                 ApiError, ApiException, GlobalExceptionHandler, PageResponse,
│   │   │                           Auditable, Text
│   │   ├── config/                 AppProperties, SecurityConfig, OpenApiConfig
│   │   ├── favorite/               Favorite, FavoriteController, FavoriteId, FavoriteRepository,
│   │   │                           FavoriteService
│   │   ├── image/                  ImageController, ImageStorage, ImageValidator, ImageType,
│   │   │                           LocalImageStorage
│   │   ├── meta/                   MetaController
│   │   ├── notification/           Notification, NotificationController, NotificationRepository,
│   │   │                           NotificationService, NotificationType
│   │   ├── recipe/                 Recipe, RecipeController, RecipeDtos, RecipeIngredient,
│   │   │                           RecipeInstruction, RecipeMapper, RecipeRepository,
│   │   │                           RecipeService, RecipeSpecifications, RecipeStatus,
│   │   │                           Ingredient, IngredientRepository, Category, Cuisine,
│   │   │                           DietaryTag, Difficulty
│   │   ├── report/                 Report, ReportController, ReportRepository, ReportService,
│   │   │                           ReportStatus, ReportTargetType
│   │   ├── review/                 Review, ReviewController, ReviewRepository, ReviewService
│   │   ├── security/               AuthCookies, AuthUser, CurrentUser, JwtAuthenticationFilter,
│   │   │                           JwtService, RateLimitFilter, RateLimiter,
│   │   │                           SpaCsrfTokenRequestHandler, JsonSecurityHandlers
│   │   ├── seed/                   DevDataSeeder
│   │   └── user/                   User, UserController, UserDtos, UserRepository, UserService,
│   │                               Role
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   ├── db/migration/V1__initial_schema.sql
│   │   └── seed/recipes.json
│   └── src/test/java/com/recipehub/
│       ├── ai/                     AiAssistantIntegrationTest, AiOutputMapperTest,
│       │                           AnthropicAiProviderTest, RuleBasedMatchingTest
│       ├── auth/                   AuthIntegrationTest
│       ├── common/                 TextTest
│       ├── community/              CommunityIntegrationTest
│       ├── db/                     MigrationAndConstraintTest
│       ├── image/                  ImageTypeTest, ImageUploadIntegrationTest
│       ├── recipe/                 RecipeIntegrationTest, SearchIntegrationTest
│       ├── review/                 ReviewServiceTest
│       ├── security/               JwtServiceTest, PasswordHashingTest, RateLimitIntegrationTest,
│       │                           RateLimiterTest
│       └── support/                IntegrationTest, PostgresTestContainer
├── backups/.gitkeep
├── database/init/01-create-app-role.sh
├── docker-compose.yml
├── docs/
│   ├── API.md
│   ├── ARCHITECTURE.md
│   ├── DATABASE.md
│   ├── SECURITY.md
│   └── TROUBLESHOOTING.md
├── frontend/
│   ├── .dockerignore
│   ├── Dockerfile
│   ├── index.html
│   ├── nginx.conf
│   ├── package.json
│   ├── package-lock.json
│   ├── public/
│   │   ├── favicon.svg
│   │   └── images/seed/            13 SVG recipe illustrations
│   ├── src/
│   │   ├── App.tsx
│   │   ├── main.tsx
│   │   ├── index.css
│   │   ├── api/                    client.ts, endpoints.ts
│   │   ├── components/
│   │   │   ├── recipes/            FavoriteButton, FilterPanel, ImageUploader, RecipeCard,
│   │   │   │                       SearchBar, TagInput, filters.ts
│   │   │   └── ui/                 Button, Chip, Dialog, Feedback, Field, Pagination, Rating,
│   │   │                           SafeImage, Toast
│   │   ├── features/
│   │   │   ├── auth/               AuthContext, authSchemas
│   │   │   └── recipes/            CommentsSection, RecipeForm, ReportButton, ReviewsSection,
│   │   │                           recipeSchema
│   │   ├── hooks/                  useDebounce, useDocumentTitle
│   │   ├── layouts/                MainLayout, Navbar, Footer
│   │   ├── lib/                    queryClient
│   │   ├── pages/                  HomePage, ExplorePage, RecipeDetailPage, CreateRecipePage,
│   │   │                           EditRecipePage, LoginPage, RegisterPage, ProfilePage,
│   │   │                           PublicProfilePage, MyRecipesPage, FavoritesPage,
│   │   │                           NotificationsPage, AiAssistantPage, AdminDashboardPage,
│   │   │                           NotFoundPage, AccessDeniedPage
│   │   ├── routes/                 guards.tsx
│   │   ├── types/                  index.ts
│   │   ├── utils/                  format.ts, labels.ts, scale.ts
│   │   └── test/                   setup, renderWith, mockApi, fixtures,
│   │                               scale, filters, recipeSchema, Feedback, LoginPage,
│   │                               RegisterPage, ExplorePage, FavoriteButton, RecipeForm,
│   │                               HomePage (11 test files)
│   ├── tsconfig.json, tsconfig.app.json, tsconfig.node.json
│   └── vite.config.ts
└── scripts/
    ├── start.sh, start.ps1
    ├── smoke-test.sh, smoke-test.ps1
    ├── backup.sh, backup.ps1
    ├── restore.sh, restore.ps1
    └── reset.sh, reset.ps1
```

## What is NOT in the archive

- `.env` — contains generated secrets; `.env.example` with placeholder values is
  included instead.
- `backend/target/` — Maven build output; rebuilt inside the Docker build stage.
- `frontend/node_modules/` — npm dependencies; reinstalled by `npm ci` inside the
  Docker build stage.
- `frontend/dist/` — Vite production build output; rebuilt inside the Docker build
  stage.
- `backups/*/` — runtime backup snapshots.

---

## Verification report

This section records exactly what was tested, what passed, and what was not tested.

### Tests executed

| Suite | Result | How |
|---|---|---|
| Backend unit + integration tests | **83/83 pass** | `mvn test` with JDK 21 and Testcontainers PostgreSQL |
| Frontend Vitest + React Testing Library | **46/46 pass** | `npm test` with Node 22 |
| Frontend production build | **Clean** (zero errors, zero warnings) | `npm run build` |
| Bash smoke tests | **39/39 pass** | `scripts/smoke-test.sh` against the running stack |
| PowerShell smoke tests | **22/22 pass** | `scripts/smoke-test.ps1` against the running stack |
| Browser journey (Chromium) | **21/21 pass** | Playwright script exercising every page, desktop and mobile viewports |

### Mutation checks (frontend)

Two deliberate code mutations were tested to confirm that the test suite catches real
regressions:

1. **Removing `cuisine` from filter serialisation** → 2 Explore tests failed ✓
2. **Removing the optimistic rollback in FavoriteButton** → the rollback test failed ✓

Both mutations were reverted after confirming the failures.

### Infrastructure verified

| Check | Result |
|---|---|
| `docker compose up --build -d` via `scripts/start.sh` | All 3 containers healthy |
| Data persistence across `docker compose down` / `up` | 20 recipes, 7 users, uploaded image all survived |
| `scripts/backup.sh` + `scripts/restore.sh` | Deleted recipe restored; smoke tests 39/39 after restore |
| `scripts/backup.ps1` | Backup created successfully |
| `scripts/reset.sh` / `scripts/reset.ps1` | Cancel on wrong confirmation works; destructive path not tested in production |
| `scripts/start.sh` / `scripts/start.ps1` secret generation | Tested in isolated copies with stub docker; both generate random secrets correctly |
| PowerShell script syntax | All `.ps1` files parse with 0 errors |
| Application role privileges | `recipehub_app` can INSERT but cannot CREATE tables |

### Secret hygiene

| Check | Result |
|---|---|
| Docker image environment variables | No secrets in `recipehub-backend:local` or `recipehub-frontend:local` |
| Docker container logs | No secrets found in backend, frontend or database logs |
| Source files grep | No generated secret values found in any source file |
| `.env` excluded from archive | Confirmed; `.env.example` with `CHANGE_ME` placeholders is included |

### What was NOT tested

These items are stated plainly because they were not exercised:

1. **The Claude AI provider against the live Anthropic API.** Integration tests use a
   fake HTTP server. The provider has not been exercised with a real API key. The
   rule-based fallback and the 503 error path are both tested.

2. **The `scripts/reset.sh` destructive path in production.** The cancel path was
   tested. The destructive action (`docker compose down --volumes`) was not triggered
   as a verification step because it would destroy the running stack.

3. **Windows-native Docker builds.** The PowerShell scripts were tested for syntax and
   logic, but the full `docker compose up --build` was run on Linux only.

4. **Multi-replica deployment.** The in-memory rate limiter, noted as a known
   limitation, was not tested behind multiple backend instances.

5. **HTTPS / production TLS.** The app was tested over HTTP on localhost only.

6. **Browser testing beyond Chromium.** Safari and Firefox were not tested. The app
   uses standard CSS and JS and should work, but this is not verified.

7. **Email delivery.** There is no email system. No email verification or password
   reset flow exists.

---

*Generated on 2026-10-16. The numbers above reflect actual test runs in this build
session, not estimates or projections.*
