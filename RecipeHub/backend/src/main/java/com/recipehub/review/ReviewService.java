package com.recipehub.review;

import com.recipehub.common.ApiException;
import com.recipehub.common.PageResponse;
import com.recipehub.common.Text;
import com.recipehub.notification.NotificationService;
import com.recipehub.notification.NotificationType;
import com.recipehub.recipe.Recipe;
import com.recipehub.recipe.RecipeRepository;
import com.recipehub.security.AuthUser;
import com.recipehub.user.User;
import com.recipehub.user.UserDtos.AuthorSummary;
import com.recipehub.user.UserRepository;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class ReviewService {
    private final ReviewRepository reviews;
    private final RecipeRepository recipes;
    private final UserRepository users;
    private final NotificationService notifications;

    public ReviewService(ReviewRepository reviews, RecipeRepository recipes, UserRepository users,
                         NotificationService notifications) {
        this.reviews = reviews;
        this.recipes = recipes;
        this.users = users;
        this.notifications = notifications;
    }

    public record ReviewRequest(@NotNull @Min(1) @Max(5) Integer rating, @Size(max = 2000) String body) {}

    public record ReviewView(Long id, Long recipeId, int rating, String body, AuthorSummary author,
                             Instant createdAt, Instant updatedAt, boolean mine) {}

    public record RatingStats(BigDecimal average, int count, Map<Integer, Long> histogram) {}

    public record ReviewMutationResult(ReviewView review, RatingStats stats) {}

    @Transactional(readOnly = true)
    public PageResponse<ReviewView> list(Long recipeId, Long viewerId, int page, int size) {
        visibleRecipe(recipeId);
        return PageResponse.of(reviews.findByRecipeIdOrderByCreatedAtDesc(recipeId, PageRequest.of(page, size)),
                r -> view(r, viewerId));
    }

    @Transactional(readOnly = true)
    public RatingStats stats(Long recipeId) {
        Recipe r = visibleRecipe(recipeId);
        Map<Integer, Long> hist = new LinkedHashMap<>();
        for (int i = 5; i >= 1; i--) hist.put(i, 0L);
        for (Object[] row : reviews.ratingHistogram(recipeId)) {
            hist.put(((Number) row[0]).intValue(), ((Number) row[1]).longValue());
        }
        return new RatingStats(r.getAvgRating(), r.getReviewCount(), hist);
    }

    @Transactional
    public ReviewMutationResult create(AuthUser user, Long recipeId, ReviewRequest req) {
        Recipe recipe = visibleRecipe(recipeId);
        if (recipe.getAuthor().getId().equals(user.id())) {
            throw ApiException.badRequest("You cannot review your own recipe");
        }
        if (reviews.existsByRecipeIdAndUserId(recipeId, user.id())) {
            throw ApiException.conflict("You have already reviewed this recipe. Edit your existing review instead.");
        }
        User author = users.getReferenceById(user.id());
        Review r = new Review();
        r.setRecipe(recipe);
        r.setUser(author);
        r.setRating(req.rating().shortValue());
        r.setBody(Text.cleanToNull(req.body()));
        reviews.saveAndFlush(r);
        notifications.notify(recipe.getAuthor(), user.id(), NotificationType.REVIEW,
                user.displayName() + " rated \"" + recipe.getTitle() + "\" " + req.rating() + "/5",
                "/recipes/" + recipe.getSlug());
        Long reviewId = r.getId();
        recipes.refreshRatingStats(recipeId);
        return result(reviewId, user.id(), recipeId);
    }

    @Transactional
    public ReviewMutationResult update(AuthUser user, Long reviewId, ReviewRequest req) {
        Review r = reviews.findById(reviewId).orElseThrow(() -> ApiException.notFound("Review"));
        if (!r.getUser().getId().equals(user.id())) {
            throw ApiException.forbidden("You can only edit your own reviews");
        }
        r.setRating(req.rating().shortValue());
        r.setBody(Text.cleanToNull(req.body()));
        reviews.saveAndFlush(r);
        Long recipeId = r.getRecipe().getId();
        recipes.refreshRatingStats(recipeId);
        return result(reviewId, user.id(), recipeId);
    }

    /** Owners delete their own reviews; admins may delete any review. */
    @Transactional
    public RatingStats delete(AuthUser user, Long reviewId) {
        Review r = reviews.findById(reviewId).orElseThrow(() -> ApiException.notFound("Review"));
        if (!r.getUser().getId().equals(user.id()) && !user.isAdmin()) {
            throw ApiException.forbidden("You can only delete your own reviews");
        }
        Long recipeId = r.getRecipe().getId();
        if (!r.getUser().getId().equals(user.id())) {
            notifications.notify(r.getUser(), user.id(), NotificationType.MODERATION,
                    "Your review on \"" + r.getRecipe().getTitle() + "\" was removed by a moderator.", null);
        }
        reviews.delete(r);
        reviews.flush();
        recipes.refreshRatingStats(recipeId);
        Recipe fresh = recipes.findById(recipeId).orElseThrow();
        return new RatingStats(fresh.getAvgRating(), fresh.getReviewCount(), null);
    }

    private ReviewMutationResult result(Long reviewId, Long viewerId, Long recipeId) {
        Review fresh = reviews.findById(reviewId).orElseThrow();
        Recipe recipe = recipes.findById(recipeId).orElseThrow();
        return new ReviewMutationResult(view(fresh, viewerId),
                new RatingStats(recipe.getAvgRating(), recipe.getReviewCount(), null));
    }

    private Recipe visibleRecipe(Long recipeId) {
        return recipes.findById(recipeId).filter(Recipe::isPubliclyVisible)
                .orElseThrow(() -> ApiException.notFound("Recipe"));
    }

    private static ReviewView view(Review r, Long viewerId) {
        return new ReviewView(r.getId(), r.getRecipe().getId(), r.getRating(), r.getBody(),
                AuthorSummary.from(r.getUser()), r.getCreatedAt(), r.getUpdatedAt(),
                viewerId != null && viewerId.equals(r.getUser().getId()));
    }
}
