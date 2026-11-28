package com.recipehub.recipe;

import com.recipehub.common.Text;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.util.Collection;

/**
 * Composable, parameterised search predicates. Every filter is ANDed with the others, so no
 * filter silently overrides another. User text is bound as a parameter with LIKE wildcards escaped.
 */
public final class RecipeSpecifications {
    private RecipeSpecifications() {}

    public static Specification<Recipe> publiclyVisible() {
        return (root, q, cb) -> cb.and(cb.equal(root.get("status"), RecipeStatus.PUBLISHED),
                cb.isFalse(root.get("hidden")));
    }

    public static Specification<Recipe> textMatches(String text) {
        if (text == null || text.isBlank()) return null;
        String pattern = Text.likeContains(text.trim());
        return (root, q, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), pattern, '\\'),
                cb.like(cb.lower(root.get("description")), pattern, '\\'));
    }

    /** Recipe must contain EVERY requested ingredient (each matched by substring). */
    public static Specification<Recipe> containsAllIngredients(Collection<String> names) {
        if (names == null || names.isEmpty()) return null;
        Specification<Recipe> spec = Specification.where(null);
        for (String name : names) {
            String pattern = Text.likeContains(Text.normalizeName(name));
            spec = spec.and((root, q, cb) -> {
                Subquery<Long> sub = q.subquery(Long.class);
                Root<RecipeIngredient> ri = sub.from(RecipeIngredient.class);
                Join<RecipeIngredient, Ingredient> ing = ri.join("ingredient");
                sub.select(ri.get("id")).where(
                        cb.equal(ri.get("recipe"), root),
                        cb.like(ing.get("name"), pattern, '\\'));
                return cb.exists(sub);
            });
        }
        return spec;
    }

    public static Specification<Recipe> cuisineIn(Collection<Cuisine> cuisines) {
        if (cuisines == null || cuisines.isEmpty()) return null;
        return (root, q, cb) -> root.get("cuisine").in(cuisines);
    }

    public static Specification<Recipe> categoryIn(Collection<Category> categories) {
        if (categories == null || categories.isEmpty()) return null;
        return (root, q, cb) -> root.get("category").in(categories);
    }

    public static Specification<Recipe> difficultyIn(Collection<Difficulty> difficulties) {
        if (difficulties == null || difficulties.isEmpty()) return null;
        return (root, q, cb) -> root.get("difficulty").in(difficulties);
    }

    /** Recipe must carry EVERY requested dietary tag. */
    public static Specification<Recipe> hasAllTags(Collection<DietaryTag> tags) {
        if (tags == null || tags.isEmpty()) return null;
        Specification<Recipe> spec = Specification.where(null);
        for (DietaryTag tag : tags) {
            spec = spec.and((root, q, cb) -> cb.isMember(tag, root.<Collection<DietaryTag>>get("dietaryTags")));
        }
        return spec;
    }

    public static Specification<Recipe> maxTotalMinutes(Integer max) {
        if (max == null) return null;
        return (root, q, cb) -> cb.le(root.get("totalMinutes"), max);
    }

    public static Specification<Recipe> authoredBy(Long authorId) {
        return (root, q, cb) -> cb.equal(root.get("author").get("id"), authorId);
    }
}
