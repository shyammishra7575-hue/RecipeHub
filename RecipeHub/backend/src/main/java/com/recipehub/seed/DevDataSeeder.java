package com.recipehub.seed;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipehub.comment.CommentService;
import com.recipehub.common.Text;
import com.recipehub.config.AppProperties;
import com.recipehub.favorite.FavoriteService;
import com.recipehub.recipe.*;
import com.recipehub.recipe.RecipeDtos.IngredientLine;
import com.recipehub.recipe.RecipeDtos.Nutrition;
import com.recipehub.recipe.RecipeDtos.RecipeRequest;
import com.recipehub.review.ReviewRepository;
import com.recipehub.review.ReviewService;
import com.recipehub.security.AuthUser;
import com.recipehub.user.Role;
import com.recipehub.user.User;
import com.recipehub.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.*;

/**
 * DEVELOPMENT ONLY. Loads demo users, recipes, reviews, comments and favorites when
 * APP_SEED_ENABLED=true. Safe to run repeatedly: every item is skipped if it already exists.
 * Demo accounts share the password from APP_SEED_DEMO_PASSWORD. Disable in production.
 */
@Component
@ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true")
public class DevDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final UserRepository users;
    private final RecipeRepository recipes;
    private final ReviewRepository reviewRepo;
    private final RecipeService recipeService;
    private final ReviewService reviewService;
    private final CommentService commentService;
    private final FavoriteService favoriteService;
    private final PasswordEncoder encoder;
    private final ObjectMapper mapper;
    private final AppProperties props;

    public DevDataSeeder(UserRepository users, RecipeRepository recipes, ReviewRepository reviewRepo,
                         RecipeService recipeService, ReviewService reviewService, CommentService commentService,
                         FavoriteService favoriteService, PasswordEncoder encoder, ObjectMapper mapper,
                         AppProperties props) {
        this.users = users;
        this.recipes = recipes;
        this.reviewRepo = reviewRepo;
        this.recipeService = recipeService;
        this.reviewService = reviewService;
        this.commentService = commentService;
        this.favoriteService = favoriteService;
        this.encoder = encoder;
        this.mapper = mapper;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        String password = props.seed().demoPassword();
        if (password == null || password.length() < 8) {
            log.warn("APP_SEED_DEMO_PASSWORD is missing or shorter than 8 characters; skipping demo data");
            return;
        }
        JsonNode root;
        try (InputStream in = new ClassPathResource("seed/recipes.json").getInputStream()) {
            root = mapper.readTree(in);
        }
        Map<String, User> byEmail = new HashMap<>();
        int newUsers = 0;
        for (JsonNode u : root.get("users")) {
            String email = u.get("email").asText();
            User user = users.findByEmail(email).orElse(null);
            if (user == null) {
                user = new User();
                user.setEmail(email);
                user.setDisplayName(u.get("displayName").asText());
                user.setBio(u.path("bio").asText(null));
                user.setRole(Role.valueOf(u.get("role").asText()));
                user.setPasswordHash(encoder.encode(password));
                users.save(user);
                newUsers++;
            }
            byEmail.put(email, user);
        }

        Map<String, Long> recipeIds = new HashMap<>();
        Set<String> createdNow = new HashSet<>();
        for (String section : List.of("recipes", "drafts")) {
            for (JsonNode r : root.get(section)) {
                String title = r.get("title").asText();
                String slug = Text.slugify(title);
                Optional<Recipe> existing = recipes.findBySlug(slug);
                if (existing.isPresent()) {
                    recipeIds.put(title, existing.get().getId());
                    continue;
                }
                User author = byEmail.get(r.get("author").asText());
                var detail = recipeService.create(author.getId(), toRequest(r,
                        section.equals("recipes") ? RecipeStatus.PUBLISHED : RecipeStatus.DRAFT));
                recipeIds.put(title, detail.id());
                createdNow.add(title);
            }
        }

        for (JsonNode rv : root.get("reviews")) {
            User u = byEmail.get(rv.get(0).asText());
            Long recipeId = recipeIds.get(rv.get(1).asText());
            if (recipeId == null || reviewRepo.existsByRecipeIdAndUserId(recipeId, u.getId())) continue;
            reviewService.create(AuthUser.from(u), recipeId,
                    new ReviewService.ReviewRequest(rv.get(2).asInt(), rv.get(3).isNull() ? null : rv.get(3).asText()));
        }
        for (JsonNode c : root.get("comments")) {
            if (!createdNow.contains(c.get(1).asText())) continue; // only on first creation, keeps reruns idempotent
            User u = byEmail.get(c.get(0).asText());
            commentService.create(AuthUser.from(u), recipeIds.get(c.get(1).asText()),
                    new CommentService.CommentRequest(c.get(2).asText()));
        }
        for (JsonNode f : root.get("favorites")) {
            User u = byEmail.get(f.get(0).asText());
            Long recipeId = recipeIds.get(f.get(1).asText());
            if (recipeId != null) favoriteService.add(AuthUser.from(u), recipeId);
        }
        log.info("Development seed data checked: {} new users, {} new recipes. DEMO ACCOUNTS ARE FOR LOCAL USE ONLY.",
                newUsers, createdNow.size());
    }

    private static RecipeRequest toRequest(JsonNode r, RecipeStatus status) {
        List<IngredientLine> ingredients = new ArrayList<>();
        for (JsonNode i : r.get("ingredients")) {
            ingredients.add(new IngredientLine(i.get(0).asText(),
                    i.get(1).isNull() ? null : new BigDecimal(i.get(1).asText()),
                    i.get(2).isNull() ? null : i.get(2).asText(),
                    i.get(3).isNull() ? null : i.get(3).asText()));
        }
        List<String> steps = new ArrayList<>();
        r.get("steps").forEach(s -> steps.add(s.asText()));
        Set<DietaryTag> tags = EnumSet.noneOf(DietaryTag.class);
        r.get("tags").forEach(t -> tags.add(DietaryTag.valueOf(t.asText())));
        JsonNode n = r.get("nutrition");
        Nutrition nutrition = n == null ? null : new Nutrition(n.get("calories").asInt(),
                new BigDecimal(n.get("proteinG").asText()), new BigDecimal(n.get("carbsG").asText()),
                new BigDecimal(n.get("fatG").asText()));
        return new RecipeRequest(r.get("title").asText(), r.get("description").asText(), r.get("image").asText(),
                Cuisine.valueOf(r.get("cuisine").asText()), Category.valueOf(r.get("category").asText()),
                r.get("prep").asInt(), r.get("cook").asInt(), Difficulty.valueOf(r.get("difficulty").asText()),
                r.get("servings").asInt(), tags, ingredients, steps, nutrition, status, false);
    }
}
