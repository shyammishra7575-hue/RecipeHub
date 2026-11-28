package com.recipehub.community;

import com.recipehub.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Favorites, reviews, comments, reports, notifications and admin moderation. */
class CommunityIntegrationTest extends IntegrationTest {
    TestUser author;
    TestUser alice;
    TestUser bob;
    long recipeId;

    @BeforeEach
    void setUp() throws Exception {
        author = register("Author");
        alice = register("Alice");
        bob = register("Bob");
        recipeId = createRecipe(author, recipePayload("Community Pasta"));
    }

    // ---------------------------------------------------------------- favorites

    @Test
    void favoritesAreIdempotentCountedAndListed() throws Exception {
        mvc.perform(as(alice, put("/api/v1/recipes/" + recipeId + "/favorite")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.favorited").value(true))
                .andExpect(jsonPath("$.favoriteCount").value(1));
        mvc.perform(as(alice, put("/api/v1/recipes/" + recipeId + "/favorite")))
                .andExpect(jsonPath("$.favoriteCount").value(1));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM favorites", Integer.class)).isEqualTo(1);

        mvc.perform(as(alice, get("/api/v1/favorites"))).andExpect(jsonPath("$.content[0].id").value((int) recipeId))
                .andExpect(jsonPath("$.content[0].favorited").value(true));
        mvc.perform(as(alice, get("/api/v1/recipes/" + recipeId))).andExpect(jsonPath("$.favorited").value(true));
        mvc.perform(as(bob, get("/api/v1/recipes/" + recipeId))).andExpect(jsonPath("$.favorited").value(false));

        mvc.perform(as(alice, delete("/api/v1/recipes/" + recipeId + "/favorite")))
                .andExpect(jsonPath("$.favorited").value(false)).andExpect(jsonPath("$.favoriteCount").value(0));
        mvc.perform(as(alice, get("/api/v1/favorites"))).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void favoritingRequiresAuthentication() throws Exception {
        mvc.perform(put("/api/v1/recipes/" + recipeId + "/favorite")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- reviews

    @Test
    void reviewsComputeAverageFromRealRows() throws Exception {
        review(alice, 5, "Loved it").andExpect(status().isCreated())
                .andExpect(jsonPath("$.stats.average").value(5.0)).andExpect(jsonPath("$.stats.count").value(1));
        review(bob, 2, null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.stats.average").value(3.5)).andExpect(jsonPath("$.stats.count").value(2));

        mvc.perform(get("/api/v1/recipes/" + recipeId)).andExpect(jsonPath("$.avgRating").value(3.5))
                .andExpect(jsonPath("$.reviewCount").value(2));
        mvc.perform(get("/api/v1/recipes/" + recipeId + "/reviews/stats"))
                .andExpect(jsonPath("$.histogram.5").value(1)).andExpect(jsonPath("$.histogram.2").value(1));
        mvc.perform(as(alice, get("/api/v1/recipes/" + recipeId))).andExpect(jsonPath("$.myRating").value(5));
    }

    @Test
    void oneReviewPerUserAndNoSelfReview() throws Exception {
        review(alice, 4, "Good").andExpect(status().isCreated());
        review(alice, 1, "Changed my mind").andExpect(status().isConflict());
        review(author, 5, "My own recipe is great").andExpect(status().isBadRequest());
        review(bob, 6, null).andExpect(status().isBadRequest());
        review(bob, 0, null).andExpect(status().isBadRequest());
    }

    @Test
    void onlyOwnersEditReviewsAndAdminsCanRemoveThem() throws Exception {
        long reviewId = read(review(alice, 4, "Good").andReturn()).at("/review/id").asLong();
        mvc.perform(as(bob, put("/api/v1/reviews/" + reviewId)).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("rating", 1)))).andExpect(status().isForbidden());
        mvc.perform(as(bob, delete("/api/v1/reviews/" + reviewId))).andExpect(status().isForbidden());

        mvc.perform(as(alice, put("/api/v1/reviews/" + reviewId)).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("rating", 2, "body", "Second try was worse"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.review.rating").value(2))
                .andExpect(jsonPath("$.stats.average").value(2.0));

        TestUser admin = registerAdmin("Mod");
        mvc.perform(as(admin, delete("/api/v1/reviews/" + reviewId))).andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0)).andExpect(jsonPath("$.average").value(0));
    }

    // ---------------------------------------------------------------- comments

    @Test
    void commentsSupportOwnerEditAndDelete() throws Exception {
        MvcResult created = comment(alice, "Can I use penne?").andExpect(status().isCreated())
                .andExpect(jsonPath("$.mine").value(true)).andReturn();
        long id = read(created).get("id").asLong();

        mvc.perform(as(bob, put("/api/v1/comments/" + id)).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("body", "hacked")))).andExpect(status().isForbidden());
        mvc.perform(as(bob, delete("/api/v1/comments/" + id))).andExpect(status().isForbidden());

        mvc.perform(as(alice, put("/api/v1/comments/" + id)).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("body", "Can I use rigatoni?"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.edited").value(true));
        mvc.perform(get("/api/v1/recipes/" + recipeId + "/comments"))
                .andExpect(jsonPath("$.content[0].body").value("Can I use rigatoni?"))
                .andExpect(jsonPath("$.content[0].mine").value(false));
        mvc.perform(as(alice, delete("/api/v1/comments/" + id))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/recipes/" + recipeId + "/comments")).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void commentLengthIsValidated() throws Exception {
        comment(alice, "   ").andExpect(status().isBadRequest());
        comment(alice, "x".repeat(1001)).andExpect(status().isBadRequest());
        comment(alice, "x".repeat(1000)).andExpect(status().isCreated());
    }

    @Test
    void commentsAreStoredAsPlainTextAndReturnedVerbatim() throws Exception {
        comment(alice, "<script>alert('x')</script>").andExpect(status().isCreated())
                .andExpect(jsonPath("$.body").value("<script>alert('x')</script>"));
        // The API returns JSON only; the React UI renders it as text (never as HTML).
    }

    // ---------------------------------------------------------------- moderation

    @Test
    void reportAndModerationFlowHidesContent() throws Exception {
        long commentId = read(comment(bob, "Buy cheap watches at spam.example").andReturn()).get("id").asLong();
        MvcResult report = mvc.perform(as(alice, post("/api/v1/reports")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("targetType", "COMMENT", "targetId", commentId, "reason", "This is spam"))))
                .andExpect(status().isCreated()).andReturn();
        long reportId = read(report).get("id").asLong();
        mvc.perform(as(alice, post("/api/v1/reports")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("targetType", "COMMENT", "targetId", commentId, "reason", "Again spam"))))
                .andExpect(status().isConflict());

        mvc.perform(as(alice, get("/api/v1/admin/reports"))).andExpect(status().isForbidden());
        TestUser admin = registerAdmin("Mod");
        mvc.perform(as(admin, get("/api/v1/admin/reports").param("status", "OPEN")))
                .andExpect(jsonPath("$.content[0].targetPreview").value(containsString("cheap watches")));
        mvc.perform(as(admin, post("/api/v1/admin/reports/" + reportId + "/resolve")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("action", "HIDE_CONTENT", "note", "spam"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESOLVED"));

        mvc.perform(get("/api/v1/recipes/" + recipeId + "/comments")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(as(admin, get("/api/v1/recipes/" + recipeId + "/comments")))
                .andExpect(jsonPath("$.content[0].hidden").value(true));
        mvc.perform(as(bob, get("/api/v1/notifications"))).andExpect(jsonPath("$.content[0].type").value("MODERATION"));
    }

    @Test
    void adminCanHideRecipesAndManageUsers() throws Exception {
        TestUser admin = registerAdmin("Mod");
        mvc.perform(as(admin, patch("/api/v1/admin/recipes/" + recipeId + "/visibility")).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("hidden", true, "reason", "Copyright complaint")))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/recipes/" + recipeId)).andExpect(status().isNotFound());
        mvc.perform(as(author, get("/api/v1/recipes/" + recipeId))).andExpect(status().isOk())
                .andExpect(jsonPath("$.hidden").value(true)).andExpect(jsonPath("$.hiddenReason").value("Copyright complaint"));

        mvc.perform(as(admin, get("/api/v1/admin/stats"))).andExpect(jsonPath("$.hiddenRecipes").value(1));
        mvc.perform(as(admin, patch("/api/v1/admin/users/" + bob.id())).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("enabled", false)))).andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(as(bob, get("/api/v1/auth/me"))).andExpect(status().isUnauthorized());
        mvc.perform(as(admin, patch("/api/v1/admin/users/" + admin.id())).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("role", "USER")))).andExpect(status().isBadRequest());
    }

    @Test
    void normalUsersCannotReachAnyAdminEndpoint() throws Exception {
        for (String path : new String[]{"/api/v1/admin/stats", "/api/v1/admin/users", "/api/v1/admin/recipes", "/api/v1/admin/reports"}) {
            mvc.perform(as(alice, get(path))).andExpect(status().isForbidden());
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
        mvc.perform(as(alice, patch("/api/v1/admin/users/" + bob.id())).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("role", "ADMIN")))).andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- notifications

    @Test
    void authorsAreNotifiedOfActivityButNotOfTheirOwn() throws Exception {
        review(alice, 5, "Yum").andExpect(status().isCreated());
        comment(bob, "Nice!").andExpect(status().isCreated());
        comment(author, "Thanks!").andExpect(status().isCreated());
        mvc.perform(as(author, get("/api/v1/notifications/unread-count"))).andExpect(jsonPath("$.count").value(2));
        mvc.perform(as(author, post("/api/v1/notifications/read-all"))).andExpect(status().isNoContent());
        mvc.perform(as(author, get("/api/v1/notifications/unread-count"))).andExpect(jsonPath("$.count").value(0));
    }

    private org.springframework.test.web.servlet.ResultActions review(TestUser u, int rating, String text) throws Exception {
        Map<String, Object> b = new java.util.HashMap<>();
        b.put("rating", rating);
        if (text != null) b.put("body", text);
        return mvc.perform(as(u, post("/api/v1/recipes/" + recipeId + "/reviews")).contentType(MediaType.APPLICATION_JSON)
                .content(body(b)));
    }

    private org.springframework.test.web.servlet.ResultActions comment(TestUser u, String text) throws Exception {
        return mvc.perform(as(u, post("/api/v1/recipes/" + recipeId + "/comments")).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("body", text))));
    }
}
