package com.recipehub.ai;

import com.recipehub.ai.AiDtos.*;
import com.recipehub.common.Text;
import com.recipehub.recipe.Category;
import com.recipehub.recipe.Cuisine;
import com.recipehub.recipe.DietaryTag;
import com.recipehub.recipe.Difficulty;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Validates and normalises untrusted LLM output into the same structure as ordinary recipes. */
final class AiOutputMapper {
    private AiOutputMapper() {}

    static List<Suggestion> toSuggestions(LlmSchemas.RecipeIdeas ideas) {
        if (ideas == null || ideas.recipes() == null) {
            throw new AiUnavailableException("The AI provider returned an empty response");
        }
        List<Suggestion> out = new ArrayList<>();
        for (LlmSchemas.RecipeIdea idea : ideas.recipes()) {
            if (idea == null || blank(idea.title()) || idea.ingredients() == null || idea.ingredients().isEmpty()
                    || idea.instructions() == null || idea.instructions().isEmpty()) {
                continue; // drop incomplete ideas rather than showing broken recipes
            }
            List<SuggestedIngredient> ingredients = idea.ingredients().stream()
                    .filter(i -> i != null && !blank(i.name()))
                    .limit(40)
                    .map(i -> new SuggestedIngredient(clip(i.name(), 80),
                            i.quantity() > 0 && i.quantity() < 100000
                                    ? BigDecimal.valueOf(i.quantity()).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros() : null,
                            blank(i.unit()) ? null : clip(i.unit(), 20)))
                    .toList();
            List<String> steps = idea.instructions().stream().filter(s -> !blank(s)).limit(30)
                    .map(s -> clip(s, 2000)).toList();
            if (ingredients.isEmpty() || steps.isEmpty()) continue;
            out.add(new Suggestion(clip(idea.title(), 120), clip(Objects.toString(idea.description(), ""), 2000),
                    parse(Cuisine.class, idea.cuisine(), Cuisine.OTHER),
                    parse(Category.class, idea.category(), Category.DINNER),
                    parse(Difficulty.class, idea.difficulty(), Difficulty.MEDIUM),
                    clamp(idea.prepMinutes(), 0, 1440), clamp(idea.cookMinutes(), 0, 1440),
                    clamp(idea.servings(), 1, 100), tags(idea.dietaryTags()), ingredients, steps,
                    List.of(), List.of(), null, null, null, null));
            if (out.size() == 4) break;
        }
        if (out.isEmpty()) {
            throw new AiUnavailableException("The AI provider did not return any complete recipes. Please try again.");
        }
        return out;
    }

    static List<Substitution> toSubstitutions(LlmSchemas.Substitutions subs) {
        if (subs == null || subs.substitutions() == null) {
            throw new AiUnavailableException("The AI provider returned an empty response");
        }
        return subs.substitutions().stream()
                .filter(s -> s != null && !blank(s.substitute()))
                .limit(6)
                .map(s -> new Substitution(clip(s.substitute(), 120), clip(Objects.toString(s.ratio(), ""), 200),
                        clip(Objects.toString(s.notes(), ""), 500)))
                .toList();
    }

    static Set<DietaryTag> tags(List<String> raw) {
        Set<DietaryTag> tags = EnumSet.noneOf(DietaryTag.class);
        if (raw != null) {
            for (String t : raw) {
                DietaryTag tag = parse(DietaryTag.class, t, null);
                if (tag != null) tags.add(tag);
            }
        }
        return tags;
    }

    static <E extends Enum<E>> E parse(Class<E> type, String value, E fallback) {
        if (value == null) return fallback;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_'));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String clip(String s, int max) {
        String c = Text.clean(s);
        return c.length() > max ? c.substring(0, max) : c;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
