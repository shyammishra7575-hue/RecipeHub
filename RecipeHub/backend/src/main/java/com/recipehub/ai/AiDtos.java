package com.recipehub.ai;

import com.recipehub.recipe.Category;
import com.recipehub.recipe.Cuisine;
import com.recipehub.recipe.DietaryTag;
import com.recipehub.recipe.Difficulty;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

public final class AiDtos {
    private AiDtos() {}

    public static final String DISCLAIMER = "Suggestions are generated automatically and have not been reviewed by a "
            + "chef, dietitian or medical professional. Nutrition and allergen information is not verified. "
            + "Always check ingredient labels and cross-contamination risks, especially for allergies.";

    public enum Mode { INGREDIENTS, LEFTOVERS, PERSONALIZED }

    /** AUTO uses the configured LLM when AI_ENABLED=true; RULE_BASED forces the deterministic matcher. */
    public enum Engine { AUTO, RULE_BASED }

    public record SuggestRequest(
            @NotNull Mode mode,
            @Size(max = 25, message = "List at most 25 ingredients") List<@NotBlank @Size(max = 40) String> ingredients,
            @Size(max = 10) Set<@NotNull DietaryTag> dietaryTags,
            @Min(5) @Max(1440) Integer maxMinutes,
            Cuisine cuisine,
            Difficulty difficulty,
            @Min(1) @Max(20) Integer servings,
            @Size(max = 300) String notes,
            Engine engine) {}

    public record SubstitutionRequest(
            @NotBlank @Size(max = 60) String ingredient,
            @Size(max = 200) String context,
            @Size(max = 10) Set<@NotNull DietaryTag> dietaryTags,
            Engine engine) {}

    public record SuggestedIngredient(String name, BigDecimal quantity, String unit) {}

    public record Suggestion(String title, String description, Cuisine cuisine, Category category,
                             Difficulty difficulty, int prepMinutes, int cookMinutes, int servings,
                             Set<DietaryTag> dietaryTags, List<SuggestedIngredient> ingredients,
                             List<String> instructions, List<String> matchedIngredients,
                             List<String> missingIngredients, Long existingRecipeId, String existingRecipeSlug,
                             String imageUrl, Double matchScore) {}

    public record SuggestResponse(String engine, String provider, String model, String label, String disclaimer,
                                  String notice, List<Suggestion> suggestions) {}

    public record Substitution(String substitute, String ratio, String notes) {}

    public record SubstitutionResponse(String engine, String provider, String model, String label, String disclaimer,
                                       String ingredient, List<Substitution> substitutions, String notice) {}

    public record AiStatus(boolean llmEnabled, String provider, String model, String activeEngine, String description) {}
}
