package com.recipehub.ai;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.util.List;

/**
 * JSON shapes requested from the LLM via structured outputs. The SDK derives a JSON schema from these
 * records and the provider is constrained to it; {@link AiOutputMapper} still re-validates and clamps
 * every value before anything reaches the user.
 */
public final class LlmSchemas {
    private LlmSchemas() {}

    public record RecipeIdeas(@JsonPropertyDescription("Between 1 and 4 recipe ideas") List<RecipeIdea> recipes) {}

    public record RecipeIdea(
            String title,
            @JsonPropertyDescription("One or two sentences") String description,
            @JsonPropertyDescription("One of: ITALIAN, MEXICAN, INDIAN, CHINESE, JAPANESE, THAI, FRENCH, MEDITERRANEAN, AMERICAN, MIDDLE_EASTERN, KOREAN, GREEK, SPANISH, VIETNAMESE, OTHER")
            String cuisine,
            @JsonPropertyDescription("One of: BREAKFAST, LUNCH, DINNER, DESSERT, SNACK, APPETIZER, SOUP, SALAD, BEVERAGE, SIDE")
            String category,
            @JsonPropertyDescription("One of: EASY, MEDIUM, HARD") String difficulty,
            int prepMinutes,
            int cookMinutes,
            int servings,
            @JsonPropertyDescription("Zero or more of: VEGETARIAN, VEGAN, GLUTEN_FREE, DAIRY_FREE, NUT_FREE, LOW_CARB, KETO, HIGH_PROTEIN, PESCATARIAN, HALAL")
            List<String> dietaryTags,
            List<IdeaIngredient> ingredients,
            @JsonPropertyDescription("Ordered cooking steps, one action per step") List<String> instructions) {}

    public record IdeaIngredient(
            @JsonPropertyDescription("Ingredient name only, e.g. 'red onion'") String name,
            @JsonPropertyDescription("Numeric amount; use 0 when the amount is 'to taste'") double quantity,
            @JsonPropertyDescription("Unit such as g, ml, cup, tbsp, tsp, piece; empty string if none") String unit) {}

    public record Substitutions(List<SubstitutionIdea> substitutions) {}

    public record SubstitutionIdea(String substitute,
                                   @JsonPropertyDescription("e.g. '1 cup butter = 3/4 cup oil'") String ratio,
                                   @JsonPropertyDescription("Effect on taste/texture and any caveats") String notes) {}
}
