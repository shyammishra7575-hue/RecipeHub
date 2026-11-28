package com.recipehub.ai;

import com.recipehub.recipe.Category;
import com.recipehub.recipe.Cuisine;
import com.recipehub.recipe.DietaryTag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiOutputMapperTest {
    @Test
    void normalisesAndClampsUntrustedValues() {
        var idea = new LlmSchemas.RecipeIdea("  Tasty Bowl ", "desc", "thai", "Main course???", "easy", -10, 99999, 0,
                List.of("vegan", "MADE_UP"), List.of(new LlmSchemas.IdeaIngredient("rice", 200, "g"),
                new LlmSchemas.IdeaIngredient("salt", 0, ""), new LlmSchemas.IdeaIngredient(" ", 1, "g")),
                List.of("Cook rice.", " "));
        var s = AiOutputMapper.toSuggestions(new LlmSchemas.RecipeIdeas(List.of(idea))).get(0);
        assertThat(s.title()).isEqualTo("Tasty Bowl");
        assertThat(s.cuisine()).isEqualTo(Cuisine.THAI);
        assertThat(s.category()).isEqualTo(Category.DINNER);
        assertThat(s.prepMinutes()).isZero();
        assertThat(s.cookMinutes()).isEqualTo(1440);
        assertThat(s.servings()).isEqualTo(1);
        assertThat(s.dietaryTags()).containsExactly(DietaryTag.VEGAN);
        assertThat(s.ingredients()).hasSize(2);
        assertThat(s.ingredients().get(1).quantity()).as("'to taste' becomes no quantity").isNull();
        assertThat(s.instructions()).containsExactly("Cook rice.");
    }

    @Test
    void incompleteOutputIsAnErrorNotAFakeSuccess() {
        var broken = new LlmSchemas.RecipeIdea("No steps", "d", "ITALIAN", "DINNER", "EASY", 1, 1, 1, List.of(),
                List.of(new LlmSchemas.IdeaIngredient("x", 1, "g")), List.of());
        assertThatThrownBy(() -> AiOutputMapper.toSuggestions(new LlmSchemas.RecipeIdeas(List.of(broken))))
                .isInstanceOf(AiUnavailableException.class);
        assertThatThrownBy(() -> AiOutputMapper.toSuggestions(null)).isInstanceOf(AiUnavailableException.class);
    }
}
