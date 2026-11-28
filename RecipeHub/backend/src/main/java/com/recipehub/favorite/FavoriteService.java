package com.recipehub.favorite;

import com.recipehub.common.ApiException;
import com.recipehub.common.PageResponse;
import com.recipehub.notification.NotificationService;
import com.recipehub.notification.NotificationType;
import com.recipehub.recipe.Recipe;
import com.recipehub.recipe.RecipeDtos.RecipeSummary;
import com.recipehub.recipe.RecipeRepository;
import com.recipehub.recipe.RecipeService;
import com.recipehub.security.AuthUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FavoriteService {
    private final FavoriteRepository favorites;
    private final RecipeRepository recipes;
    private final RecipeService recipeService;
    private final NotificationService notifications;

    public FavoriteService(FavoriteRepository favorites, RecipeRepository recipes, RecipeService recipeService,
                           NotificationService notifications) {
        this.favorites = favorites;
        this.recipes = recipes;
        this.recipeService = recipeService;
        this.notifications = notifications;
    }

    public record FavoriteState(Long recipeId, boolean favorited, int favoriteCount) {}

    /** Idempotent: favoriting twice leaves exactly one row. */
    @Transactional
    public FavoriteState add(AuthUser user, Long recipeId) {
        Recipe r = recipes.findById(recipeId).filter(Recipe::isPubliclyVisible)
                .orElseThrow(() -> ApiException.notFound("Recipe"));
        int inserted = favorites.insertIfAbsent(user.id(), recipeId);
        if (inserted > 0) {
            notifications.notify(r.getAuthor(), user.id(), NotificationType.FAVORITE,
                    user.displayName() + " saved your recipe \"" + r.getTitle() + "\"", "/recipes/" + r.getSlug());
        }
        recipes.refreshFavoriteCount(recipeId);
        return state(user.id(), recipeId);
    }

    @Transactional
    public FavoriteState remove(AuthUser user, Long recipeId) {
        if (!recipes.existsById(recipeId)) throw ApiException.notFound("Recipe");
        favorites.deleteByUserAndRecipe(user.id(), recipeId);
        recipes.refreshFavoriteCount(recipeId);
        return state(user.id(), recipeId);
    }

    private FavoriteState state(Long userId, Long recipeId) {
        Recipe fresh = recipes.findById(recipeId).orElseThrow();
        boolean fav = favorites.existsById(new FavoriteId(userId, recipeId));
        return new FavoriteState(recipeId, fav, fresh.getFavoriteCount());
    }

    @Transactional(readOnly = true)
    public PageResponse<RecipeSummary> list(Long userId, int page, int size) {
        Page<Favorite> p = favorites.findVisibleByUser(userId, PageRequest.of(page, size));
        return PageResponse.ofList(p, recipeService.toSummaries(p.getContent().stream().map(Favorite::getRecipe).toList()));
    }
}
