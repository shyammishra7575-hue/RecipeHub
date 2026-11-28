package com.recipehub.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base class for integration tests: full Spring context, real PostgreSQL (Testcontainers) migrated by
 * Flyway, and MockMvc driving the real security filter chain. Requires a running Docker engine.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTest {
    public static final String PASSWORD = "Str0ng!Passw0rd";
    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected JdbcTemplate jdbc;

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry r) {
        var pg = PostgresTestContainer.INSTANCE;
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
        r.add("spring.flyway.user", pg::getUsername);
        r.add("spring.flyway.password", pg::getPassword);
    }

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("TRUNCATE notifications, reports, comments, reviews, favorites, recipe_instructions, "
                + "recipe_ingredients, recipe_dietary_tags, recipes, ingredients, refresh_tokens, users RESTART IDENTITY CASCADE");
    }

    /** A signed-in test user: its auth cookies are attached to requests via {@link #as}. */
    public record TestUser(long id, String email, Cookie[] cookies) {}

    protected TestUser register(String displayName) throws Exception {
        String email = "user" + SEQ.incrementAndGet() + "@test.local";
        MvcResult res = mvc.perform(post("/api/v1/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "displayName", displayName,
                                "password", PASSWORD, "confirmPassword", PASSWORD))))
                .andExpect(status().isCreated()).andReturn();
        long id = json.readTree(res.getResponse().getContentAsString()).at("/user/id").asLong();
        return new TestUser(id, email, res.getResponse().getCookies());
    }

    protected TestUser registerAdmin(String displayName) throws Exception {
        TestUser u = register(displayName);
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", u.id());
        return u; // role is re-read from the DB on every request
    }

    protected static MockHttpServletRequestBuilder as(TestUser u, MockHttpServletRequestBuilder b) {
        return b.cookie(accessOnly(u.cookies())).with(csrf());
    }

    private static Cookie[] accessOnly(Cookie[] cookies) {
        return Arrays.stream(cookies).filter(c -> c.getName().equals("rh_access")).toArray(Cookie[]::new);
    }

    protected String body(Object o) throws Exception {
        return json.writeValueAsString(o);
    }

    protected JsonNode read(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString());
    }

    /** A valid recipe payload; callers override fields as needed. */
    protected Map<String, Object> recipePayload(String title) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", title);
        m.put("description", "A tasty test recipe description.");
        m.put("cuisine", "ITALIAN");
        m.put("category", "DINNER");
        m.put("prepMinutes", 10);
        m.put("cookMinutes", 20);
        m.put("difficulty", "EASY");
        m.put("servings", 4);
        m.put("dietaryTags", List.of("VEGETARIAN"));
        m.put("ingredients", List.of(
                Map.of("name", "Spaghetti", "quantity", 400, "unit", "g"),
                Map.of("name", "Tomatoes", "quantity", 3, "unit", "")));
        m.put("instructions", List.of("Boil the pasta.", "Make the sauce and combine."));
        m.put("status", "PUBLISHED");
        return m;
    }

    protected long createRecipe(TestUser u, Map<String, Object> payload) throws Exception {
        MvcResult r = mvc.perform(as(u, post("/api/v1/recipes")).contentType(MediaType.APPLICATION_JSON)
                .content(body(payload))).andExpect(status().isCreated()).andReturn();
        return read(r).get("id").asLong();
    }
}
