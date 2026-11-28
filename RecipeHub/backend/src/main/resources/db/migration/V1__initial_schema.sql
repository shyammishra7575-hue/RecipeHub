-- RecipeHub initial schema
-- Managed by Flyway. Never edit an applied migration; add a new V<n>__*.sql file instead.

CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- ---------------------------------------------------------------------------
-- Users and sessions
-- ---------------------------------------------------------------------------
CREATE TABLE users (
    id             BIGSERIAL PRIMARY KEY,
    email          VARCHAR(254) NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,
    display_name   VARCHAR(50)  NOT NULL,
    bio            VARCHAR(500),
    avatar_url     VARCHAR(500),
    role           VARCHAR(10)  NOT NULL DEFAULT 'USER',
    enabled        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_email_lower CHECK (email = lower(email))
);
CREATE UNIQUE INDEX ux_users_email ON users (email);

CREATE TABLE refresh_tokens (
    id           BIGSERIAL PRIMARY KEY,
    user_id      BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash   VARCHAR(64) NOT NULL,
    family_id    UUID        NOT NULL,
    expires_at   TIMESTAMPTZ NOT NULL,
    revoked_at   TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_refresh_tokens_hash ON refresh_tokens (token_hash);
CREATE INDEX ix_refresh_tokens_family ON refresh_tokens (family_id);
CREATE INDEX ix_refresh_tokens_user ON refresh_tokens (user_id);

-- ---------------------------------------------------------------------------
-- Recipes
-- ---------------------------------------------------------------------------
CREATE TABLE recipes (
    id              BIGSERIAL PRIMARY KEY,
    slug            VARCHAR(160)  NOT NULL,
    title           VARCHAR(120)  NOT NULL,
    description     VARCHAR(2000) NOT NULL,
    image_url       VARCHAR(500),
    cuisine         VARCHAR(30)   NOT NULL,
    category        VARCHAR(30)   NOT NULL,
    prep_minutes    INTEGER       NOT NULL,
    cook_minutes    INTEGER       NOT NULL,
    total_minutes   INTEGER GENERATED ALWAYS AS (prep_minutes + cook_minutes) STORED,
    difficulty      VARCHAR(10)   NOT NULL,
    servings        INTEGER       NOT NULL,
    calories        INTEGER,
    protein_g       NUMERIC(7, 1),
    carbs_g         NUMERIC(7, 1),
    fat_g           NUMERIC(7, 1),
    status          VARCHAR(10)   NOT NULL DEFAULT 'DRAFT',
    hidden          BOOLEAN       NOT NULL DEFAULT FALSE,
    hidden_reason   VARCHAR(300),
    ai_generated    BOOLEAN       NOT NULL DEFAULT FALSE,
    avg_rating      NUMERIC(3, 2) NOT NULL DEFAULT 0,
    review_count    INTEGER       NOT NULL DEFAULT 0,
    favorite_count  INTEGER       NOT NULL DEFAULT 0,
    view_count      BIGINT        NOT NULL DEFAULT 0,
    author_id       BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    published_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_recipes_status CHECK (status IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT ck_recipes_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT ck_recipes_cuisine CHECK (cuisine IN ('ITALIAN','MEXICAN','INDIAN','CHINESE','JAPANESE','THAI','FRENCH',
        'MEDITERRANEAN','AMERICAN','MIDDLE_EASTERN','KOREAN','GREEK','SPANISH','VIETNAMESE','OTHER')),
    CONSTRAINT ck_recipes_category CHECK (category IN ('BREAKFAST','LUNCH','DINNER','DESSERT','SNACK','APPETIZER',
        'SOUP','SALAD','BEVERAGE','SIDE')),
    CONSTRAINT ck_recipes_prep CHECK (prep_minutes BETWEEN 0 AND 1440),
    CONSTRAINT ck_recipes_cook CHECK (cook_minutes BETWEEN 0 AND 1440),
    CONSTRAINT ck_recipes_servings CHECK (servings BETWEEN 1 AND 100),
    CONSTRAINT ck_recipes_rating CHECK (avg_rating BETWEEN 0 AND 5),
    CONSTRAINT ck_recipes_counts CHECK (review_count >= 0 AND favorite_count >= 0 AND view_count >= 0),
    CONSTRAINT ck_recipes_nutrition CHECK (
        (calories IS NULL OR calories >= 0) AND (protein_g IS NULL OR protein_g >= 0)
        AND (carbs_g IS NULL OR carbs_g >= 0) AND (fat_g IS NULL OR fat_g >= 0))
);
CREATE UNIQUE INDEX ux_recipes_slug ON recipes (slug);
CREATE INDEX ix_recipes_author ON recipes (author_id);
CREATE INDEX ix_recipes_public ON recipes (status, hidden, created_at DESC);
CREATE INDEX ix_recipes_cuisine ON recipes (cuisine);
CREATE INDEX ix_recipes_category ON recipes (category);
CREATE INDEX ix_recipes_total_minutes ON recipes (total_minutes);
CREATE INDEX ix_recipes_rating ON recipes (avg_rating DESC, review_count DESC);
CREATE INDEX ix_recipes_popularity ON recipes (favorite_count DESC, review_count DESC);
CREATE INDEX ix_recipes_title_trgm ON recipes USING gin (lower(title) gin_trgm_ops);
CREATE INDEX ix_recipes_description_trgm ON recipes USING gin (lower(description) gin_trgm_ops);

CREATE TABLE recipe_dietary_tags (
    recipe_id  BIGINT      NOT NULL REFERENCES recipes (id) ON DELETE CASCADE,
    tag        VARCHAR(20) NOT NULL,
    PRIMARY KEY (recipe_id, tag),
    CONSTRAINT ck_dietary_tag CHECK (tag IN ('VEGETARIAN','VEGAN','GLUTEN_FREE','DAIRY_FREE','NUT_FREE','LOW_CARB',
        'KETO','HIGH_PROTEIN','PESCATARIAN','HALAL'))
);
CREATE INDEX ix_recipe_dietary_tags_tag ON recipe_dietary_tags (tag);

CREATE TABLE ingredients (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(80) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_ingredients_name CHECK (name = lower(btrim(name)) AND length(name) > 0)
);
CREATE UNIQUE INDEX ux_ingredients_name ON ingredients (name);
CREATE INDEX ix_ingredients_name_trgm ON ingredients USING gin (name gin_trgm_ops);

CREATE TABLE recipe_ingredients (
    id             BIGSERIAL PRIMARY KEY,
    recipe_id      BIGINT        NOT NULL REFERENCES recipes (id) ON DELETE CASCADE,
    ingredient_id  BIGINT        NOT NULL REFERENCES ingredients (id) ON DELETE RESTRICT,
    position       INTEGER       NOT NULL,
    quantity       NUMERIC(10, 3),
    unit           VARCHAR(20),
    note           VARCHAR(120),
    CONSTRAINT ck_recipe_ingredients_qty CHECK (quantity IS NULL OR quantity > 0),
    CONSTRAINT ux_recipe_ingredient UNIQUE (recipe_id, ingredient_id)
);
CREATE INDEX ix_recipe_ingredients_ingredient ON recipe_ingredients (ingredient_id);

CREATE TABLE recipe_instructions (
    id           BIGSERIAL PRIMARY KEY,
    recipe_id    BIGINT        NOT NULL REFERENCES recipes (id) ON DELETE CASCADE,
    step_number  INTEGER       NOT NULL,
    text         VARCHAR(2000) NOT NULL,
    CONSTRAINT ck_recipe_instructions_step CHECK (step_number >= 1),
    CONSTRAINT ux_recipe_instruction_step UNIQUE (recipe_id, step_number)
);

-- ---------------------------------------------------------------------------
-- Community: favorites, reviews, comments
-- ---------------------------------------------------------------------------
CREATE TABLE favorites (
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    recipe_id   BIGINT      NOT NULL REFERENCES recipes (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, recipe_id)
);
CREATE INDEX ix_favorites_recipe ON favorites (recipe_id);

CREATE TABLE reviews (
    id          BIGSERIAL PRIMARY KEY,
    recipe_id   BIGINT        NOT NULL REFERENCES recipes (id) ON DELETE CASCADE,
    user_id     BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    rating      SMALLINT      NOT NULL,
    body        VARCHAR(2000),
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT ux_reviews_recipe_user UNIQUE (recipe_id, user_id)
);
CREATE INDEX ix_reviews_recipe ON reviews (recipe_id, created_at DESC);
CREATE INDEX ix_reviews_user ON reviews (user_id);

CREATE TABLE comments (
    id          BIGSERIAL PRIMARY KEY,
    recipe_id   BIGINT        NOT NULL REFERENCES recipes (id) ON DELETE CASCADE,
    user_id     BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    body        VARCHAR(1000) NOT NULL,
    hidden      BOOLEAN       NOT NULL DEFAULT FALSE,
    edited      BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_comments_body CHECK (length(btrim(body)) > 0)
);
CREATE INDEX ix_comments_recipe ON comments (recipe_id, created_at DESC);
CREATE INDEX ix_comments_user ON comments (user_id);

-- ---------------------------------------------------------------------------
-- Moderation and notifications
-- ---------------------------------------------------------------------------
CREATE TABLE reports (
    id            BIGSERIAL PRIMARY KEY,
    reporter_id   BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    target_type   VARCHAR(10)  NOT NULL,
    target_id     BIGINT       NOT NULL,
    reason        VARCHAR(500) NOT NULL,
    status        VARCHAR(10)  NOT NULL DEFAULT 'OPEN',
    resolution    VARCHAR(300),
    resolved_by   BIGINT       REFERENCES users (id) ON DELETE SET NULL,
    resolved_at   TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_reports_target CHECK (target_type IN ('RECIPE', 'COMMENT', 'REVIEW')),
    CONSTRAINT ck_reports_status CHECK (status IN ('OPEN', 'RESOLVED', 'DISMISSED'))
);
-- one open report per reporter and target
CREATE UNIQUE INDEX ux_reports_open ON reports (reporter_id, target_type, target_id) WHERE status = 'OPEN';
CREATE INDEX ix_reports_status ON reports (status, created_at DESC);

CREATE TABLE notifications (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type        VARCHAR(20)  NOT NULL,
    message     VARCHAR(300) NOT NULL,
    link        VARCHAR(300),
    read_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_notifications_type CHECK (type IN ('REVIEW', 'COMMENT', 'FAVORITE', 'MODERATION'))
);
CREATE INDEX ix_notifications_user ON notifications (user_id, created_at DESC);
CREATE INDEX ix_notifications_unread ON notifications (user_id) WHERE read_at IS NULL;
