package com.recipehub.recipe;

import com.recipehub.common.Text;
import com.recipehub.recipe.RecipeDtos.*;
import com.recipehub.user.UserDtos.AuthorSummary;

import java.util.EnumSet;
import java.util.Set;

final class RecipeMapper {
    private RecipeMapper() {}

    static RecipeSummary summary(Recipe r, boolean favorited) {
        return new RecipeSummary(r.getId(), r.getSlug(), r.getTitle(), Text.truncate(r.getDescription(), 220),
                r.getImageUrl(), r.getCuisine(), r.getCategory(), r.getDifficulty(), r.getPrepMinutes(),
                r.getCookMinutes(), r.computedTotalMinutes(), r.getServings(), tags(r), r.getAvgRating(),
                r.getReviewCount(), r.getFavoriteCount(), r.getStatus(), r.isHidden(), r.isAiGenerated(),
                AuthorSummary.from(r.getAuthor()), r.getCreatedAt(), favorited);
    }

    static RecipeDetail detail(Recipe r, boolean favorited, boolean canEdit, Integer myRating) {
        Nutrition nutrition = (r.getCalories() == null && r.getProteinG() == null && r.getCarbsG() == null
                && r.getFatG() == null) ? null
                : new Nutrition(r.getCalories(), r.getProteinG(), r.getCarbsG(), r.getFatG());
        return new RecipeDetail(r.getId(), r.getSlug(), r.getTitle(), r.getDescription(), r.getImageUrl(),
                r.getCuisine(), r.getCategory(), r.getDifficulty(), r.getPrepMinutes(), r.getCookMinutes(),
                r.computedTotalMinutes(), r.getServings(), tags(r),
                r.getIngredients().stream().map(ri -> new IngredientView(ri.getIngredient().getName(),
                        ri.getQuantity() == null ? null : ri.getQuantity().stripTrailingZeros(), ri.getUnit(),
                        ri.getNote())).toList(),
                r.getInstructions().stream().map(RecipeInstruction::getText).toList(),
                nutrition, r.getAvgRating(), r.getReviewCount(), r.getFavoriteCount(), r.getViewCount(),
                r.getStatus(), r.isHidden(), canEdit ? r.getHiddenReason() : null, r.isAiGenerated(),
                AuthorSummary.from(r.getAuthor()), r.getCreatedAt(), r.getUpdatedAt(), r.getPublishedAt(),
                favorited, canEdit, myRating);
    }

    private static Set<DietaryTag> tags(Recipe r) {
        return r.getDietaryTags().isEmpty() ? EnumSet.noneOf(DietaryTag.class) : EnumSet.copyOf(r.getDietaryTags());
    }
}
