package com.recipehub.review;

import com.recipehub.common.ApiException;
import com.recipehub.notification.NotificationService;
import com.recipehub.recipe.Recipe;
import com.recipehub.recipe.RecipeRepository;
import com.recipehub.recipe.RecipeStatus;
import com.recipehub.security.AuthUser;
import com.recipehub.user.Role;
import com.recipehub.user.User;
import com.recipehub.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Pure unit tests (Mockito) for review business rules, independent of the database. */
@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {
    @Mock ReviewRepository reviews;
    @Mock RecipeRepository recipes;
    @Mock UserRepository users;
    @Mock NotificationService notifications;
    @InjectMocks ReviewService service;

    User author;
    Recipe recipe;
    final AuthUser alice = new AuthUser(2L, "alice@test", "Alice", Role.USER);
    final AuthUser bob = new AuthUser(3L, "bob@test", "Bob", Role.USER);

    @BeforeEach
    void setUp() {
        author = new User();
        author.setId(1L);
        recipe = new Recipe();
        recipe.setId(10L);
        recipe.setAuthor(author);
        recipe.setStatus(RecipeStatus.PUBLISHED);
    }

    @Test
    void authorCannotReviewOwnRecipe() {
        when(recipes.findById(10L)).thenReturn(Optional.of(recipe));
        AuthUser self = new AuthUser(1L, "a@test", "Author", Role.USER);
        assertThatThrownBy(() -> service.create(self, 10L, new ReviewService.ReviewRequest(5, null)))
                .isInstanceOf(ApiException.class).hasMessageContaining("own recipe");
        verify(reviews, never()).saveAndFlush(any());
    }

    @Test
    void secondReviewBySameUserIsAConflict() {
        when(recipes.findById(10L)).thenReturn(Optional.of(recipe));
        when(reviews.existsByRecipeIdAndUserId(10L, 2L)).thenReturn(true);
        assertThatThrownBy(() -> service.create(alice, 10L, new ReviewService.ReviewRequest(4, "again")))
                .isInstanceOfSatisfying(ApiException.class, e -> org.assertj.core.api.Assertions.assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void hiddenRecipesCannotBeReviewed() {
        recipe.setHidden(true);
        when(recipes.findById(10L)).thenReturn(Optional.of(recipe));
        assertThatThrownBy(() -> service.create(alice, 10L, new ReviewService.ReviewRequest(4, null)))
                .isInstanceOf(ApiException.class).hasMessageContaining("not found");
    }

    @Test
    void onlyTheOwnerMayEditAReview() {
        Review r = new Review();
        r.setId(5L);
        User aliceUser = new User();
        aliceUser.setId(2L);
        r.setUser(aliceUser);
        r.setRecipe(recipe);
        when(reviews.findById(5L)).thenReturn(Optional.of(r));
        assertThatThrownBy(() -> service.update(bob, 5L, new ReviewService.ReviewRequest(1, "x")))
                .isInstanceOfSatisfying(ApiException.class, e -> org.assertj.core.api.Assertions.assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(recipes, never()).refreshRatingStats(any());
    }
}
