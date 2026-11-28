package com.recipehub.db;

import com.recipehub.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifies the Flyway schema itself: migrations applied, constraints and generated columns enforced by PostgreSQL. */
class MigrationAndConstraintTest extends IntegrationTest {

    @Test
    void flywayMigrationsAppliedSuccessfully() {
        Integer failed = jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE success = false", Integer.class);
        Integer applied = jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE success = true", Integer.class);
        assertThat(failed).isZero();
        assertThat(applied).isGreaterThanOrEqualTo(1);
        for (String table : new String[]{"users", "recipes", "ingredients", "recipe_ingredients", "recipe_instructions",
                "favorites", "reviews", "comments", "reports", "notifications", "refresh_tokens"}) {
            assertThat(jdbc.queryForObject("SELECT to_regclass(?) IS NOT NULL", Boolean.class, "public." + table))
                    .as(table).isTrue();
        }
    }

    private long user(String email) {
        return jdbc.queryForObject("INSERT INTO users (email, password_hash, display_name) VALUES (?, 'x', 'U') RETURNING id",
                Long.class, email);
    }

    private long recipe(long author, String slug) {
        return jdbc.queryForObject("""
                INSERT INTO recipes (slug, title, description, cuisine, category, prep_minutes, cook_minutes, difficulty, servings, author_id)
                VALUES (?, 'T', 'Description here', 'ITALIAN', 'DINNER', 12, 30, 'EASY', 2, ?) RETURNING id""", Long.class, slug, author);
    }

    @Test
    void totalMinutesIsGeneratedByTheDatabase() {
        long id = recipe(user("a@x.io"), "gen");
        assertThat(jdbc.queryForObject("SELECT total_minutes FROM recipes WHERE id = ?", Integer.class, id)).isEqualTo(42);
    }

    @Test
    void uniqueAndCheckConstraintsAreEnforced() {
        long u = user("b@x.io");
        long r = recipe(u, "r1");
        assertThatThrownBy(() -> user("b@x.io")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> user("UPPER@x.io")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> recipe(u, "r1")).isInstanceOf(DataIntegrityViolationException.class);

        jdbc.update("INSERT INTO reviews (recipe_id, user_id, rating) VALUES (?, ?, 4)", r, u);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO reviews (recipe_id, user_id, rating) VALUES (?, ?, 5)", r, u))
                .isInstanceOf(DataIntegrityViolationException.class);
        long u2 = user("c@x.io");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO reviews (recipe_id, user_id, rating) VALUES (?, ?, 6)", r, u2))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbc.update("INSERT INTO favorites (user_id, recipe_id) VALUES (?, ?)", u, r);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO favorites (user_id, recipe_id) VALUES (?, ?)", u, r))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbc.update("INSERT INTO ingredients (name) VALUES ('Tomato ')"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO comments (recipe_id, user_id, body) VALUES (?, ?, '   ')", r, u))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE recipes SET servings = 0 WHERE id = ?", r))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingARecipeCascadesToItsChildren() {
        long u = user("d@x.io");
        long r = recipe(u, "r2");
        jdbc.update("INSERT INTO ingredients (name) VALUES ('salt')");
        jdbc.update("INSERT INTO recipe_ingredients (recipe_id, ingredient_id, position) VALUES (?, (SELECT id FROM ingredients WHERE name='salt'), 0)", r);
        jdbc.update("INSERT INTO recipe_instructions (recipe_id, step_number, text) VALUES (?, 1, 'Step')", r);
        jdbc.update("INSERT INTO comments (recipe_id, user_id, body) VALUES (?, ?, 'hi')", r, u);
        jdbc.update("DELETE FROM recipes WHERE id = ?", r);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM recipe_ingredients", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM comments", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ingredients", Integer.class)).isEqualTo(1);
    }
}
