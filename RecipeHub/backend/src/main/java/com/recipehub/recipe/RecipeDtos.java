package com.recipehub.recipe;

import com.recipehub.user.UserDtos;
import com.recipehub.user.UserDtos.AuthorSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

public final class RecipeDtos {
    private RecipeDtos() {}

    public record IngredientLine(
            @NotBlank(message = "Ingredient name is required") @Size(max = 80) String name,
            @Positive(message = "Quantity must be greater than zero")
            @Digits(integer = 7, fraction = 3, message = "Quantity has too many digits") BigDecimal quantity,
            @Size(max = 20) String unit,
            @Size(max = 120) String note) {}

    public record Nutrition(
            @Min(0) @Max(20000) Integer calories,
            @DecimalMin("0") @DecimalMax("5000") BigDecimal proteinG,
            @DecimalMin("0") @DecimalMax("5000") BigDecimal carbsG,
            @DecimalMin("0") @DecimalMax("5000") BigDecimal fatG) {}

    /** Full create / replace payload. Only fields listed here can be set by clients (no mass assignment). */
    public record RecipeRequest(
            @NotBlank @Size(min = 3, max = 120, message = "Title must be 3-120 characters") String title,
            @NotBlank @Size(min = 10, max = 2000, message = "Description must be 10-2000 characters") String description,
            @Size(max = 500) @Pattern(regexp = UserDtos.URL_OR_UPLOAD, message = "Image must be an http(s) URL or an uploaded image")
            String imageUrl,
            @NotNull Cuisine cuisine,
            @NotNull Category category,
            @NotNull @Min(0) @Max(1440) Integer prepMinutes,
            @NotNull @Min(0) @Max(1440) Integer cookMinutes,
            @NotNull Difficulty difficulty,
            @NotNull @Min(1) @Max(100) Integer servings,
            @Size(max = 10) Set<@NotNull DietaryTag> dietaryTags,
            @NotEmpty(message = "Add at least one ingredient") @Size(max = 60) List<@Valid @NotNull IngredientLine> ingredients,
            @NotEmpty(message = "Add at least one instruction step") @Size(max = 50)
            List<@NotBlank @Size(min = 3, max = 2000, message = "Each step must be 3-2000 characters") String> instructions,
            @Valid Nutrition nutrition,
            RecipeStatus status,
            Boolean aiGenerated) {}

    /** Partial update: null means "leave unchanged". */
    public record RecipePatch(
            @Size(min = 3, max = 120) String title,
            @Size(min = 10, max = 2000) String description,
            @Size(max = 500) @Pattern(regexp = "^$|" + UserDtos.URL_OR_UPLOAD, message = "Image must be an http(s) URL or an uploaded image")
            String imageUrl,
            Cuisine cuisine,
            Category category,
            @Min(0) @Max(1440) Integer prepMinutes,
            @Min(0) @Max(1440) Integer cookMinutes,
            Difficulty difficulty,
            @Min(1) @Max(100) Integer servings,
            @Size(max = 10) Set<@NotNull DietaryTag> dietaryTags,
            @Size(min = 1, max = 60) List<@Valid @NotNull IngredientLine> ingredients,
            @Size(min = 1, max = 50) List<@NotBlank @Size(min = 3, max = 2000) String> instructions,
            @Valid Nutrition nutrition,
            RecipeStatus status) {}

    public record IngredientView(String name, BigDecimal quantity, String unit, String note) {}

    public record RecipeSummary(Long id, String slug, String title, String description, String imageUrl,
                                Cuisine cuisine, Category category, Difficulty difficulty, int prepMinutes,
                                int cookMinutes, int totalMinutes, int servings, Set<DietaryTag> dietaryTags,
                                BigDecimal avgRating, int reviewCount, int favoriteCount, RecipeStatus status,
                                boolean hidden, boolean aiGenerated, AuthorSummary author, Instant createdAt,
                                boolean favorited) {}

    public record RecipeDetail(Long id, String slug, String title, String description, String imageUrl,
                               Cuisine cuisine, Category category, Difficulty difficulty, int prepMinutes,
                               int cookMinutes, int totalMinutes, int servings, Set<DietaryTag> dietaryTags,
                               List<IngredientView> ingredients, List<String> instructions, Nutrition nutrition,
                               BigDecimal avgRating, int reviewCount, int favoriteCount, long viewCount,
                               RecipeStatus status, boolean hidden, String hiddenReason, boolean aiGenerated,
                               AuthorSummary author, Instant createdAt, Instant updatedAt, Instant publishedAt,
                               boolean favorited, boolean canEdit, Integer myRating) {}

    public enum SortOption { NEWEST, RATING, POPULAR, QUICKEST }
}
