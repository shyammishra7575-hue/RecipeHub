package com.recipehub.ai;

import com.recipehub.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** AI_ENABLED=false (test profile): the rule-based fallback must be fully functional and clearly labelled. */
class AiAssistantIntegrationTest extends IntegrationTest {
    TestUser user;

    @BeforeEach
    void setUp() throws Exception {
        TestUser chef = register("Chef");
        user = register("Hungry");
        Map<String, Object> omelette = recipePayload("Herb Omelette");
        omelette.put("category", "BREAKFAST");
        omelette.put("prepMinutes", 5);
        omelette.put("cookMinutes", 5);
        omelette.put("ingredients", List.of(Map.of("name", "eggs"), Map.of("name", "chives"), Map.of("name", "salt")));
        createRecipe(chef, omelette);
        Map<String, Object> stew = recipePayload("Beef Stew");
        stew.put("dietaryTags", List.of());
        stew.put("cookMinutes", 150);
        stew.put("ingredients", List.of(Map.of("name", "beef"), Map.of("name", "carrots"), Map.of("name", "potatoes")));
        createRecipe(chef, stew);
    }

    @Test
    void statusReportsRuleBasedMode() throws Exception {
        mvc.perform(get("/api/v1/ai/status")).andExpect(status().isOk())
                .andExpect(jsonPath("$.llmEnabled").value(false))
                .andExpect(jsonPath("$.activeEngine").value("RULE_BASED"));
    }

    @Test
    void ingredientMatchingRanksRealRecipesAndLabelsThemAsNotAi() throws Exception {
        mvc.perform(as(user, post("/api/v1/ai/suggestions")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("mode", "INGREDIENTS", "ingredients", List.of("Egg", "chives", "carrot")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.engine").value("RULE_BASED"))
                .andExpect(jsonPath("$.label").value(containsString("not AI")))
                .andExpect(jsonPath("$.disclaimer").value(containsString("cross-contamination")))
                .andExpect(jsonPath("$.suggestions[0].title").value("Herb Omelette"))
                .andExpect(jsonPath("$.suggestions[0].matchedIngredients", containsInAnyOrder("eggs", "chives")))
                .andExpect(jsonPath("$.suggestions[0].missingIngredients", hasSize(0)))
                .andExpect(jsonPath("$.suggestions[0].existingRecipeSlug").value("herb-omelette"));
    }

    @Test
    void filtersApplyToFallbackSuggestions() throws Exception {
        mvc.perform(as(user, post("/api/v1/ai/suggestions")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("mode", "LEFTOVERS", "ingredients", List.of("beef", "eggs"), "maxMinutes", 60))))
                .andExpect(jsonPath("$.suggestions[*].title", contains("Herb Omelette")));
        mvc.perform(as(user, post("/api/v1/ai/suggestions")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("mode", "INGREDIENTS", "ingredients", List.of("beef"), "dietaryTags", List.of("VEGAN")))))
                .andExpect(jsonPath("$.suggestions", hasSize(0)))
                .andExpect(jsonPath("$.notice").value(containsString("No existing recipes")));
    }

    @Test
    void invalidAndUnauthenticatedRequestsAreRejected() throws Exception {
        mvc.perform(post("/api/v1/ai/suggestions").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("mode", "INGREDIENTS", "ingredients", List.of("egg"))))).andExpect(status().isUnauthorized());
        mvc.perform(as(user, post("/api/v1/ai/suggestions")).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("mode", "INGREDIENTS", "ingredients", List.of())))).andExpect(status().isBadRequest());
        mvc.perform(as(user, post("/api/v1/ai/suggestions")).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("mode", "INGREDIENTS", "ingredients", List.of("x".repeat(41)))))).andExpect(status().isBadRequest());
    }

    @Test
    void substitutionsUseTheBuiltInTableAndRespectDiet() throws Exception {
        mvc.perform(as(user, post("/api/v1/ai/substitutions")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("ingredient", "Eggs", "dietaryTags", List.of("VEGAN")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.engine").value("RULE_BASED"))
                .andExpect(jsonPath("$.substitutions[*].substitute", hasItem("Flax egg")));
        mvc.perform(as(user, post("/api/v1/ai/substitutions")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("ingredient", "unobtainium"))))
                .andExpect(jsonPath("$.substitutions", hasSize(0))).andExpect(jsonPath("$.notice").exists());
    }
}
