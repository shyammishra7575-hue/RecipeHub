package com.recipehub.recipe;

import com.recipehub.common.ApiException;
import com.recipehub.common.PageResponse;
import com.recipehub.common.Text;
import com.recipehub.favorite.FavoriteRepository;
import com.recipehub.notification.NotificationService;
import com.recipehub.notification.NotificationType;
import com.recipehub.recipe.RecipeDtos.*;
import com.recipehub.review.ReviewRepository;
import com.recipehub.security.AuthUser;
import com.recipehub.security.CurrentUser;
import com.recipehub.user.User;
import com.recipehub.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RecipeService {
    private final RecipeRepository recipes;
    private final IngredientRepository ingredients;
    private final UserRepository users;
    private final FavoriteRepository favorites;
    private final ReviewRepository reviews;
    private final NotificationService notifications;
    private final EntityManager em;

    public RecipeService(RecipeRepository recipes, IngredientRepository ingredients, UserRepository users,
                         FavoriteRepository favorites, ReviewRepository reviews, NotificationService notifications,
                         EntityManager em) {
        this.recipes = recipes;
        this.ingredients = ingredients;
        this.users = users;
        this.favorites = favorites;
        this.reviews = reviews;
        this.notifications = notifications;
        this.em = em;
    }

    /** All search filters, combined with AND. */
    public record SearchCriteria(String q, List<String> ingredients, Set<Cuisine> cuisines, Set<Category> categories,
                                 Set<DietaryTag> dietaryTags, Set<Difficulty> difficulties, Integer maxMinutes,
                                 SortOption sort) {}

    // ------------------------------------------------------------------ queries

    @Transactional(readOnly = true)
    public PageResponse<RecipeSummary> search(SearchCriteria c, int page, int size) {
        List<String> ingredientTerms = c.ingredients() == null ? List.of() : c.ingredients().stream()
                .map(Text::normalizeName).filter(s -> s != null && !s.isBlank()).distinct().limit(10).toList();
        Specification<Recipe> spec = Specification.allOf(
                RecipeSpecifications.publiclyVisible(),
                RecipeSpecifications.textMatches(c.q()),
                RecipeSpecifications.containsAllIngredients(ingredientTerms),
                RecipeSpecifications.cuisineIn(c.cuisines()),
                RecipeSpecifications.categoryIn(c.categories()),
                RecipeSpecifications.hasAllTags(c.dietaryTags()),
                RecipeSpecifications.difficultyIn(c.difficulties()),
                RecipeSpecifications.maxTotalMinutes(c.maxMinutes()));
        Page<Recipe> result = recipes.findAll(spec, PageRequest.of(page, size, sortFor(c.sort())));
        return toSummaryPage(result);
    }

    static Sort sortFor(SortOption sort) {
        return switch (sort == null ? SortOption.NEWEST : sort) {
            case RATING -> Sort.by(Sort.Order.desc("avgRating"), Sort.Order.desc("reviewCount"), Sort.Order.desc("id"));
            case POPULAR -> Sort.by(Sort.Order.desc("favoriteCount"), Sort.Order.desc("reviewCount"),
                    Sort.Order.desc("viewCount"), Sort.Order.desc("id"));
            case QUICKEST -> Sort.by(Sort.Order.asc("totalMinutes"), Sort.Order.desc("avgRating"), Sort.Order.desc("id"));
            case NEWEST -> Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        };
    }

    @Transactional
    public RecipeDetail getById(Long id) {
        return detailFor(recipes.findById(id).orElseThrow(() -> ApiException.notFound("Recipe")));
    }

    @Transactional
    public RecipeDetail getBySlug(String slug) {
        return detailFor(recipes.findBySlug(slug).orElseThrow(() -> ApiException.notFound("Recipe")));
    }

    private RecipeDetail detailFor(Recipe r) {
        AuthUser viewer = CurrentUser.get().orElse(null);
        assertCanView(r, viewer);
        boolean isAuthor = viewer != null && viewer.id().equals(r.getAuthor().getId());
        if (!isAuthor && r.isPubliclyVisible()) {
            recipes.incrementViews(r.getId());
        }
        boolean favorited = viewer != null && !favorites.findFavoritedIds(viewer.id(), List.of(r.getId())).isEmpty();
        Integer myRating = viewer == null ? null : reviews.findByRecipeIdAndUserId(r.getId(), viewer.id())
                .map(rv -> (int) rv.getRating()).orElse(null);
        return RecipeMapper.detail(r, favorited, isAuthor, myRating);
    }

    /** Drafts and moderated recipes are visible only to their author and to admins. Others get 404. */
    static void assertCanView(Recipe r, AuthUser viewer) {
        if (r.isPubliclyVisible()) return;
        boolean allowed = viewer != null && (viewer.isAdmin() || viewer.id().equals(r.getAuthor().getId()));
        if (!allowed) throw ApiException.notFound("Recipe");
    }

    @Transactional(readOnly = true)
    public PageResponse<RecipeSummary> mine(Long userId, int page, int size) {
        Page<Recipe> result = recipes.findByAuthorId(userId,
                PageRequest.of(page, size, Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"))));
        return toSummaryPage(result);
    }

    @Transactional(readOnly = true)
    public PageResponse<RecipeSummary> publishedByAuthor(Long authorId, int page, int size) {
        Specification<Recipe> spec = Specification.allOf(RecipeSpecifications.publiclyVisible(),
                RecipeSpecifications.authoredBy(authorId));
        return toSummaryPage(recipes.findAll(spec, PageRequest.of(page, size, sortFor(SortOption.NEWEST))));
    }

    @Transactional(readOnly = true)
    public List<RecipeSummary> related(Long id, int limit) {
        Recipe r = recipes.findById(id).orElseThrow(() -> ApiException.notFound("Recipe"));
        assertCanView(r, CurrentUser.get().orElse(null));
        return toSummaries(recipes.findRelated(r.getId(), r.getCuisine(), r.getCategory(), PageRequest.of(0, limit)));
    }

    /**
     * Rule-based personalised recommendations: scores published recipes by overlap with the cuisines,
     * categories and dietary tags of the user's favorites. Falls back to top-rated recipes.
     */
    @Transactional(readOnly = true)
    public RecommendationResponse recommendations(int limit) {
        AuthUser viewer = CurrentUser.get().orElse(null);
        Specification<Recipe> base = RecipeSpecifications.publiclyVisible();
        if (viewer != null) {
            List<Long> favIds = favorites.findAllRecipeIdsByUser(viewer.id());
            if (!favIds.isEmpty()) {
                List<Recipe> favs = recipes.findAllByIdIn(favIds);
                Map<Cuisine, Long> cuisineWeight = favs.stream().collect(Collectors.groupingBy(Recipe::getCuisine, Collectors.counting()));
                Map<Category, Long> categoryWeight = favs.stream().collect(Collectors.groupingBy(Recipe::getCategory, Collectors.counting()));
                Map<DietaryTag, Long> tagWeight = favs.stream().flatMap(f -> f.getDietaryTags().stream())
                        .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
                Set<Long> exclude = new HashSet<>(favIds);
                Specification<Recipe> spec = Specification.allOf(base,
                        (root, q, cb) -> cb.notEqual(root.get("author").get("id"), viewer.id()),
                        (root, q, cb) -> cb.or(root.get("cuisine").in(cuisineWeight.keySet()),
                                root.get("category").in(categoryWeight.keySet())));
                List<Recipe> candidates = recipes.findAll(spec, PageRequest.of(0, 200, sortFor(SortOption.RATING))).getContent();
                List<Recipe> ranked = candidates.stream()
                        .filter(r -> !exclude.contains(r.getId()))
                        .sorted(Comparator.comparingDouble((Recipe r) -> -score(r, cuisineWeight, categoryWeight, tagWeight))
                                .thenComparing(Recipe::getId, Comparator.reverseOrder()))
                        .limit(limit).toList();
                if (!ranked.isEmpty()) {
                    return new RecommendationResponse("FAVORITES", toSummaries(ranked));
                }
            }
        }
        Specification<Recipe> spec = viewer == null ? base
                : Specification.allOf(base, (root, q, cb) -> cb.notEqual(root.get("author").get("id"), viewer.id()));
        List<Recipe> top = recipes.findAll(spec, PageRequest.of(0, limit, sortFor(SortOption.RATING))).getContent();
        return new RecommendationResponse("TOP_RATED", toSummaries(top));
    }

    public record RecommendationResponse(String basis, List<RecipeSummary> recipes) {}

    private static double score(Recipe r, Map<Cuisine, Long> cw, Map<Category, Long> catw, Map<DietaryTag, Long> tw) {
        double s = 3.0 * cw.getOrDefault(r.getCuisine(), 0L) + 2.0 * catw.getOrDefault(r.getCategory(), 0L);
        for (DietaryTag t : r.getDietaryTags()) s += tw.getOrDefault(t, 0L);
        return s + r.getAvgRating().doubleValue() * 0.5;
    }

    // ------------------------------------------------------------------ mutations

    @Transactional
    public RecipeDetail create(Long authorId, RecipeRequest req) {
        User author = users.findById(authorId).orElseThrow(() -> ApiException.notFound("User"));
        Recipe r = new Recipe();
        r.setAuthor(author);
        r.setSlug(uniqueSlug(req.title()));
        r.setAiGenerated(Boolean.TRUE.equals(req.aiGenerated()));
        applyScalars(r, req.title(), req.description(), req.imageUrl(), req.cuisine(), req.category(),
                req.prepMinutes(), req.cookMinutes(), req.difficulty(), req.servings(), req.nutrition());
        r.setDietaryTags(tagSet(req.dietaryTags()));
        recipes.save(r);
        replaceIngredients(r, req.ingredients());
        replaceInstructions(r, req.instructions());
        applyStatus(r, req.status() == null ? RecipeStatus.DRAFT : req.status());
        em.flush();
        em.refresh(r); // load DB-generated total_minutes
        return RecipeMapper.detail(r, false, true, null);
    }

    @Transactional
    public RecipeDetail replace(Long id, RecipeRequest req) {
        Recipe r = loadOwned(id);
        applyScalars(r, req.title(), req.description(), req.imageUrl(), req.cuisine(), req.category(),
                req.prepMinutes(), req.cookMinutes(), req.difficulty(), req.servings(), req.nutrition());
        r.setDietaryTags(tagSet(req.dietaryTags()));
        replaceIngredients(r, req.ingredients());
        replaceInstructions(r, req.instructions());
        if (req.status() != null) applyStatus(r, req.status());
        return finishUpdate(r);
    }

    /** Partial update: only non-null fields change; everything else is preserved. */
    @Transactional
    public RecipeDetail patch(Long id, RecipePatch p) {
        Recipe r = loadOwned(id);
        if (p.title() != null) {
            if (p.title().isBlank()) throw ApiException.badRequest("Title cannot be blank");
            r.setTitle(Text.clean(p.title()));
        }
        if (p.description() != null) {
            if (p.description().isBlank()) throw ApiException.badRequest("Description cannot be blank");
            r.setDescription(Text.clean(p.description()));
        }
        if (p.imageUrl() != null) r.setImageUrl(Text.cleanToNull(p.imageUrl()));
        if (p.cuisine() != null) r.setCuisine(p.cuisine());
        if (p.category() != null) r.setCategory(p.category());
        if (p.prepMinutes() != null) r.setPrepMinutes(p.prepMinutes());
        if (p.cookMinutes() != null) r.setCookMinutes(p.cookMinutes());
        if (p.difficulty() != null) r.setDifficulty(p.difficulty());
        if (p.servings() != null) r.setServings(p.servings());
        if (p.nutrition() != null) applyNutrition(r, p.nutrition());
        if (p.dietaryTags() != null) r.setDietaryTags(tagSet(p.dietaryTags()));
        if (p.ingredients() != null) replaceIngredients(r, p.ingredients());
        if (p.instructions() != null) replaceInstructions(r, p.instructions());
        if (p.status() != null) applyStatus(r, p.status());
        return finishUpdate(r);
    }

    @Transactional
    public RecipeDetail setStatus(Long id, RecipeStatus status) {
        Recipe r = loadOwned(id);
        applyStatus(r, status);
        return finishUpdate(r);
    }

    /** Authors delete their own recipes; admins may delete any recipe (moderation). */
    @Transactional
    public void delete(Long id) {
        AuthUser viewer = CurrentUser.require();
        Recipe r = recipes.findById(id).orElseThrow(() -> ApiException.notFound("Recipe"));
        boolean isAuthor = viewer.id().equals(r.getAuthor().getId());
        if (!isAuthor && !viewer.isAdmin()) {
            assertCanView(r, viewer);
            throw ApiException.forbidden("You can only delete your own recipes");
        }
        if (!isAuthor) {
            notifications.notify(r.getAuthor(), viewer.id(), NotificationType.MODERATION,
                    "Your recipe \"" + r.getTitle() + "\" was removed by a moderator.", null);
        }
        recipes.delete(r);
    }

    /** Admin moderation: hide or restore a recipe from public view. */
    @Transactional
    public RecipeSummary setHidden(Long id, boolean hidden, String reason, Long adminId) {
        Recipe r = recipes.findById(id).orElseThrow(() -> ApiException.notFound("Recipe"));
        r.setHidden(hidden);
        r.setHiddenReason(hidden ? Text.cleanToNull(reason) : null);
        r.touch();
        notifications.notify(r.getAuthor(), adminId, NotificationType.MODERATION, hidden
                ? "Your recipe \"" + r.getTitle() + "\" was hidden by a moderator" + (reason == null || reason.isBlank() ? "." : ": " + reason)
                : "Your recipe \"" + r.getTitle() + "\" is visible again.", "/recipes/" + r.getSlug());
        return RecipeMapper.summary(r, false);
    }

    // ------------------------------------------------------------------ helpers

    private Recipe loadOwned(Long id) {
        AuthUser viewer = CurrentUser.require();
        Recipe r = recipes.findById(id).orElseThrow(() -> ApiException.notFound("Recipe"));
        if (!viewer.id().equals(r.getAuthor().getId())) {
            assertCanView(r, viewer); // do not reveal drafts that exist
            throw ApiException.forbidden("You can only edit your own recipes");
        }
        return r;
    }

    private RecipeDetail finishUpdate(Recipe r) {
        r.touch();
        em.flush();
        em.refresh(r);
        boolean favorited = !favorites.findFavoritedIds(r.getAuthor().getId(), List.of(r.getId())).isEmpty();
        return RecipeMapper.detail(r, favorited, true, null);
    }

    private void applyScalars(Recipe r, String title, String description, String imageUrl, Cuisine cuisine,
                              Category category, Integer prep, Integer cook, Difficulty difficulty, Integer servings,
                              Nutrition nutrition) {
        r.setTitle(Text.clean(title));
        r.setDescription(Text.clean(description));
        r.setImageUrl(Text.cleanToNull(imageUrl));
        r.setCuisine(cuisine);
        r.setCategory(category);
        r.setPrepMinutes(prep);
        r.setCookMinutes(cook);
        r.setDifficulty(difficulty);
        r.setServings(servings);
        applyNutrition(r, nutrition);
    }

    private static void applyNutrition(Recipe r, Nutrition n) {
        r.setCalories(n == null ? null : n.calories());
        r.setProteinG(n == null ? null : n.proteinG());
        r.setCarbsG(n == null ? null : n.carbsG());
        r.setFatG(n == null ? null : n.fatG());
    }

    private static void applyStatus(Recipe r, RecipeStatus status) {
        if (status == RecipeStatus.PUBLISHED && r.getPublishedAt() == null) {
            r.setPublishedAt(Instant.now());
        }
        r.setStatus(status);
    }

    private static Set<DietaryTag> tagSet(Set<DietaryTag> tags) {
        return tags == null || tags.isEmpty() ? EnumSet.noneOf(DietaryTag.class) : EnumSet.copyOf(tags);
    }

    /**
     * Replaces the ingredient list. Names are normalised and de-duplicated against the shared
     * ingredient table; listing the same ingredient twice in one recipe is rejected.
     */
    private void replaceIngredients(Recipe r, List<IngredientLine> lines) {
        Set<String> seen = new HashSet<>();
        List<String> names = new ArrayList<>();
        for (IngredientLine line : lines) {
            String name = Text.normalizeName(line.name());
            if (name == null || name.isEmpty()) throw ApiException.badRequest("Ingredient name is required");
            if (name.length() > 80) throw ApiException.badRequest("Ingredient name is too long: " + Text.truncate(name, 30));
            if (!seen.add(name)) {
                throw ApiException.badRequest("Ingredient \"" + name + "\" is listed more than once. Combine the quantities into one line.");
            }
            names.add(name);
        }
        // Flush removals before inserts so the (recipe_id, ingredient_id) unique constraint is not hit.
        r.getIngredients().clear();
        em.flush();
        for (int i = 0; i < lines.size(); i++) {
            IngredientLine line = lines.get(i);
            RecipeIngredient ri = new RecipeIngredient();
            ri.setRecipe(r);
            ri.setIngredient(findOrCreateIngredient(names.get(i)));
            ri.setPosition(i);
            ri.setQuantity(line.quantity() == null ? null : line.quantity().setScale(3, java.math.RoundingMode.HALF_UP));
            ri.setUnit(Text.cleanToNull(line.unit()));
            ri.setNote(Text.cleanToNull(line.note()));
            r.getIngredients().add(ri);
        }
    }

    private void replaceInstructions(Recipe r, List<String> steps) {
        r.getInstructions().clear();
        em.flush();
        int n = 1;
        for (String step : steps) {
            String text = Text.clean(step);
            if (text == null || text.length() < 3) throw ApiException.badRequest("Each step must be at least 3 characters");
            RecipeInstruction ins = new RecipeInstruction();
            ins.setRecipe(r);
            ins.setStepNumber(n++);
            ins.setText(text);
            r.getInstructions().add(ins);
        }
    }

    Ingredient findOrCreateIngredient(String normalizedName) {
        return ingredients.findByName(normalizedName).orElseGet(() -> {
            ingredients.insertIfAbsent(normalizedName);
            return ingredients.findByName(normalizedName).orElseThrow();
        });
    }

    private String uniqueSlug(String title) {
        String base = Text.slugify(title);
        // Keep slugs distinguishable from numeric ids and from the SPA's /recipes/new route.
        if (base.matches("\\d+") || base.equals("new")) base = base + "-recipe";
        String slug = base;
        for (int i = 2; recipes.existsBySlug(slug); i++) {
            slug = base + "-" + i;
            if (i > 50) {
                slug = base + "-" + UUID.randomUUID().toString().substring(0, 8);
                break;
            }
        }
        return slug;
    }

    PageResponse<RecipeSummary> toSummaryPage(Page<Recipe> page) {
        return PageResponse.ofList(page, toSummaries(page.getContent()));
    }

    public List<RecipeSummary> toSummaries(List<Recipe> list) {
        Long viewerId = CurrentUser.idOrNull();
        Set<Long> favs = viewerId == null || list.isEmpty() ? Set.of()
                : favorites.findFavoritedIds(viewerId, list.stream().map(Recipe::getId).toList());
        return list.stream().map(r -> RecipeMapper.summary(r, favs.contains(r.getId()))).toList();
    }

    public static BigDecimal zeroIfNull(BigDecimal b) {
        return b == null ? BigDecimal.ZERO : b;
    }
}
