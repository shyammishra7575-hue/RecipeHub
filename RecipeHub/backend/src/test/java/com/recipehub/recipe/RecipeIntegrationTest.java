package com.recipehub.recipe;

import com.recipehub.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RecipeIntegrationTest extends IntegrationTest {

    @Test
    void createReturnsFullRecipeWithComputedFields() throws Exception {
        TestUser chef = register("Chef");
        mvc.perform(as(chef, post("/api/v1/recipes")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(recipePayload("Tomato Spaghetti!"))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/v1/recipes/")))
                .andExpect(jsonPath("$.slug").value("tomato-spaghetti"))
                .andExpect(jsonPath("$.totalMinutes").value(30))
                .andExpect(jsonPath("$.ingredients[0].name").value("spaghetti"))
                .andExpect(jsonPath("$.ingredients[1].unit").doesNotExist())
                .andExpect(jsonPath("$.instructions", hasSize(2)))
                .andExpect(jsonPath("$.author.displayName").value("Chef"))
                .andExpect(jsonPath("$.canEdit").value(true))
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void duplicateTitlesGetUniqueSlugs() throws Exception {
        TestUser chef = register("Chef");
        createRecipe(chef, recipePayload("Same Name"));
        long second = createRecipe(chef, recipePayload("Same Name"));
        mvc.perform(get("/api/v1/recipes/" + second)).andExpect(jsonPath("$.slug").value("same-name-2"));
        mvc.perform(get("/api/v1/recipes/slug/same-name-2")).andExpect(status().isOk());
    }

    @Test
    void slugsNeverCollideWithNumericIdsOrTheNewRoute() throws Exception {
        // The frontend routes /recipes/{numeric} as an id and /recipes/new as the editor.
        TestUser chef = register("Chef");
        long numeric = createRecipe(chef, recipePayload("1234"));
        long reserved = createRecipe(chef, recipePayload("New"));
        mvc.perform(get("/api/v1/recipes/" + numeric)).andExpect(jsonPath("$.slug").value("1234-recipe"));
        mvc.perform(get("/api/v1/recipes/" + reserved)).andExpect(jsonPath("$.slug").value("new-recipe"));
    }

    @Test
    void draftsAreOnlyVisibleToTheirAuthorAndAdmins() throws Exception {
        TestUser chef = register("Chef");
        TestUser other = register("Other");
        TestUser admin = registerAdmin("Admin");
        Map<String, Object> draft = recipePayload("Secret Draft");
        draft.put("status", "DRAFT");
        long id = createRecipe(chef, draft);

        mvc.perform(get("/api/v1/recipes/" + id)).andExpect(status().isNotFound());
        mvc.perform(as(other, get("/api/v1/recipes/" + id))).andExpect(status().isNotFound());
        mvc.perform(as(chef, get("/api/v1/recipes/" + id))).andExpect(status().isOk());
        mvc.perform(as(admin, get("/api/v1/recipes/" + id))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/recipes")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(as(chef, get("/api/v1/recipes/mine"))).andExpect(jsonPath("$.content[0].status").value("DRAFT"));

        mvc.perform(as(chef, post("/api/v1/recipes/" + id + "/publish"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.publishedAt").isNotEmpty());
        mvc.perform(get("/api/v1/recipes/" + id)).andExpect(status().isOk());
    }

    @Test
    void usersCannotModifyOrDeleteOthersRecipes() throws Exception {
        TestUser owner = register("Owner");
        TestUser intruder = register("Intruder");
        long id = createRecipe(owner, recipePayload("Owned Recipe"));

        mvc.perform(as(intruder, put("/api/v1/recipes/" + id)).contentType(MediaType.APPLICATION_JSON)
                .content(body(recipePayload("Hijacked")))).andExpect(status().isForbidden());
        mvc.perform(as(intruder, patch("/api/v1/recipes/" + id)).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("title", "Hijacked")))).andExpect(status().isForbidden());
        mvc.perform(as(intruder, post("/api/v1/recipes/" + id + "/unpublish"))).andExpect(status().isForbidden());
        mvc.perform(as(intruder, delete("/api/v1/recipes/" + id))).andExpect(status().isForbidden());
        mvc.perform(patch("/api/v1/recipes/" + id).with(org.springframework.security.test.web.servlet.request
                .SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("title", "Anon")))).andExpect(status().isUnauthorized());

        mvc.perform(get("/api/v1/recipes/" + id)).andExpect(jsonPath("$.title").value("Owned Recipe"));
    }

    @Test
    void adminCanDeleteAnyRecipeForModeration() throws Exception {
        TestUser owner = register("Owner");
        TestUser admin = registerAdmin("Admin");
        long id = createRecipe(owner, recipePayload("Spam Recipe"));
        mvc.perform(as(admin, delete("/api/v1/recipes/" + id))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/recipes/" + id)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ? AND type = 'MODERATION'",
                Integer.class, owner.id())).isEqualTo(1);
    }

    @Test
    void partialUpdatePreservesUntouchedFields() throws Exception {
        TestUser chef = register("Chef");
        long id = createRecipe(chef, recipePayload("Original Title"));
        mvc.perform(as(chef, patch("/api/v1/recipes/" + id)).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("title", "New Title", "servings", 6))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New Title"))
                .andExpect(jsonPath("$.servings").value(6))
                .andExpect(jsonPath("$.description").value("A tasty test recipe description."))
                .andExpect(jsonPath("$.ingredients", hasSize(2)))
                .andExpect(jsonPath("$.instructions", hasSize(2)))
                .andExpect(jsonPath("$.dietaryTags", contains("VEGETARIAN")))
                .andExpect(jsonPath("$.slug").value("original-title"));
    }

    @Test
    void fullUpdateCanReorderAndReuseIngredients() throws Exception {
        TestUser chef = register("Chef");
        long id = createRecipe(chef, recipePayload("Reorder"));
        Map<String, Object> p = recipePayload("Reorder");
        p.put("ingredients", List.of(Map.of("name", "tomatoes", "quantity", 5), Map.of("name", "SPAGHETTI", "quantity", 200, "unit", "g"),
                Map.of("name", "basil")));
        p.put("instructions", List.of("Just one step now."));
        mvc.perform(as(chef, put("/api/v1/recipes/" + id)).contentType(MediaType.APPLICATION_JSON).content(body(p)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ingredients[*].name", contains("tomatoes", "spaghetti", "basil")))
                .andExpect(jsonPath("$.instructions", hasSize(1)));
        // Ingredients are normalised and shared, never duplicated.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ingredients", Integer.class)).isEqualTo(3);
    }

    @Test
    void invalidRecipesReturnFieldErrors() throws Exception {
        TestUser chef = register("Chef");
        Map<String, Object> bad = recipePayload("x");
        bad.put("servings", 0);
        bad.put("ingredients", List.of());
        bad.put("imageUrl", "javascript:alert(1)");
        bad.put("prepMinutes", -5);
        mvc.perform(as(chef, post("/api/v1/recipes")).contentType(MediaType.APPLICATION_JSON).content(body(bad)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItems("title", "servings", "ingredients", "imageUrl", "prepMinutes")));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM recipes", Integer.class)).isZero();
    }

    @Test
    void duplicateIngredientInOneRecipeIsRejected() throws Exception {
        TestUser chef = register("Chef");
        Map<String, Object> p = recipePayload("Dupes");
        p.put("ingredients", List.of(Map.of("name", "Garlic"), Map.of("name", "  garlic ")));
        mvc.perform(as(chef, post("/api/v1/recipes")).contentType(MediaType.APPLICATION_JSON).content(body(p)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("more than once")));
    }

    @Test
    void unknownFieldsCannotMassAssignProtectedColumns() throws Exception {
        TestUser chef = register("Chef");
        Map<String, Object> p = recipePayload("Mass Assignment");
        p.put("avgRating", 5);
        p.put("reviewCount", 999);
        p.put("hidden", true);
        p.put("author", Map.of("id", 999));
        long id = createRecipe(chef, p);
        mvc.perform(get("/api/v1/recipes/" + id))
                .andExpect(jsonPath("$.avgRating").value(0))
                .andExpect(jsonPath("$.reviewCount").value(0))
                .andExpect(jsonPath("$.author.id").value((int) chef.id()));
    }

    @Test
    void relatedRecipesShareCuisineOrCategory() throws Exception {
        TestUser chef = register("Chef");
        long a = createRecipe(chef, recipePayload("Pasta One"));
        createRecipe(chef, recipePayload("Pasta Two"));
        Map<String, Object> other = recipePayload("Mochi");
        other.put("cuisine", "JAPANESE");
        other.put("category", "DESSERT");
        createRecipe(chef, other);
        mvc.perform(get("/api/v1/recipes/" + a + "/related"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", contains("Pasta Two")));
    }
}
