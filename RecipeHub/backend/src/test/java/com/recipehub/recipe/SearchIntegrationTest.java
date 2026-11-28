package com.recipehub.recipe;

import com.recipehub.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SearchIntegrationTest extends IntegrationTest {

    @BeforeEach
    void seed() throws Exception {
        TestUser chef = register("Chef");
        create(chef, "Quick Vegan Curry", "INDIAN", "DINNER", 10, 15, "EASY", List.of("VEGAN", "VEGETARIAN"), List.of("chickpeas", "coconut milk", "spinach"));
        create(chef, "Slow Lamb Curry", "INDIAN", "DINNER", 20, 120, "HARD", List.of(), List.of("lamb", "onion", "yogurt"));
        create(chef, "Chickpea Salad", "MEDITERRANEAN", "SALAD", 10, 0, "EASY", List.of("VEGAN", "VEGETARIAN", "GLUTEN_FREE"), List.of("chickpeas", "cucumber", "lemon"));
        create(chef, "100% Cocoa Brownies", "AMERICAN", "DESSERT", 15, 25, "MEDIUM", List.of("VEGETARIAN"), List.of("dark chocolate", "butter", "eggs"));
    }

    private void create(TestUser u, String title, String cuisine, String category, int prep, int cook, String difficulty,
                        List<String> tags, List<String> ingredients) throws Exception {
        Map<String, Object> p = recipePayload(title);
        p.put("cuisine", cuisine);
        p.put("category", category);
        p.put("prepMinutes", prep);
        p.put("cookMinutes", cook);
        p.put("difficulty", difficulty);
        p.put("dietaryTags", tags);
        p.put("ingredients", ingredients.stream().map(i -> Map.of("name", i)).toList());
        createRecipe(u, p);
    }

    @Test
    void textSearchMatchesTitleAndDescription() throws Exception {
        mvc.perform(get("/api/v1/recipes").param("q", "curry"))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void filtersAreCombinedNotOverridden() throws Exception {
        mvc.perform(get("/api/v1/recipes").param("q", "curry").param("diet", "VEGAN").param("maxMinutes", "30"))
                .andExpect(jsonPath("$.content[*].title", contains("Quick Vegan Curry")));
        mvc.perform(get("/api/v1/recipes").param("cuisine", "INDIAN").param("difficulty", "HARD"))
                .andExpect(jsonPath("$.content[*].title", contains("Slow Lamb Curry")));
        mvc.perform(get("/api/v1/recipes").param("diet", "VEGAN", "GLUTEN_FREE"))
                .andExpect(jsonPath("$.content[*].title", contains("Chickpea Salad")));
        mvc.perform(get("/api/v1/recipes").param("cuisine", "INDIAN,MEDITERRANEAN").param("category", "SALAD"))
                .andExpect(jsonPath("$.content[*].title", contains("Chickpea Salad")));
    }

    @Test
    void ingredientSearchRequiresAllIngredients() throws Exception {
        mvc.perform(get("/api/v1/recipes").param("ingredients", "chickpeas"))
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/v1/recipes").param("ingredients", "chickpeas", "Spinach"))
                .andExpect(jsonPath("$.content[*].title", contains("Quick Vegan Curry")));
    }

    @Test
    void likeWildcardsInUserInputAreEscaped() throws Exception {
        mvc.perform(get("/api/v1/recipes").param("q", "%")).andExpect(jsonPath("$.content[*].title", contains("100% Cocoa Brownies")));
        mvc.perform(get("/api/v1/recipes").param("q", "_")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/recipes").param("q", "'; DROP TABLE recipes; --")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/recipes")).andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test
    void sortingAndPaginationMetadata() throws Exception {
        mvc.perform(get("/api/v1/recipes").param("sort", "QUICKEST").param("size", "2"))
                .andExpect(jsonPath("$.content[0].title").value("Chickpea Salad"))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));
        mvc.perform(get("/api/v1/recipes").param("sort", "NEWEST").param("page", "1").param("size", "3"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void emptyResultsAreNotAnError() throws Exception {
        mvc.perform(get("/api/v1/recipes").param("q", "nonexistent-dish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void invalidFilterValuesAreRejected() throws Exception {
        mvc.perform(get("/api/v1/recipes").param("cuisine", "MARTIAN")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/recipes").param("size", "500")).andExpect(status().isBadRequest());
    }
}
