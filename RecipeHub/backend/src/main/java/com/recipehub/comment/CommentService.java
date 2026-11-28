package com.recipehub.comment;

import com.recipehub.common.ApiException;
import com.recipehub.common.PageResponse;
import com.recipehub.common.Text;
import com.recipehub.notification.NotificationService;
import com.recipehub.notification.NotificationType;
import com.recipehub.recipe.Recipe;
import com.recipehub.recipe.RecipeRepository;
import com.recipehub.security.AuthUser;
import com.recipehub.user.UserDtos.AuthorSummary;
import com.recipehub.user.UserRepository;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class CommentService {
    public static final int MAX_LENGTH = 1000;

    private final CommentRepository comments;
    private final RecipeRepository recipes;
    private final UserRepository users;
    private final NotificationService notifications;

    public CommentService(CommentRepository comments, RecipeRepository recipes, UserRepository users,
                          NotificationService notifications) {
        this.comments = comments;
        this.recipes = recipes;
        this.users = users;
        this.notifications = notifications;
    }

    public record CommentRequest(
            @NotBlank(message = "Comment cannot be empty")
            @Size(max = MAX_LENGTH, message = "Comment must be at most 1000 characters") String body) {}

    public record CommentView(Long id, Long recipeId, String body, AuthorSummary author, boolean edited,
                              boolean hidden, Instant createdAt, Instant updatedAt, boolean mine) {}

    @Transactional(readOnly = true)
    public PageResponse<CommentView> list(Long recipeId, AuthUser viewer, int page, int size) {
        visibleRecipe(recipeId);
        boolean includeHidden = viewer != null && viewer.isAdmin();
        Long viewerId = viewer == null ? null : viewer.id();
        return PageResponse.of(comments.findForRecipe(recipeId, includeHidden, PageRequest.of(page, size)),
                c -> view(c, viewerId));
    }

    @Transactional
    public CommentView create(AuthUser user, Long recipeId, CommentRequest req) {
        Recipe recipe = visibleRecipe(recipeId);
        Comment c = new Comment();
        c.setRecipe(recipe);
        c.setUser(users.getReferenceById(user.id()));
        c.setBody(cleanBody(req.body()));
        comments.saveAndFlush(c);
        notifications.notify(recipe.getAuthor(), user.id(), NotificationType.COMMENT,
                user.displayName() + " commented on \"" + recipe.getTitle() + "\"", "/recipes/" + recipe.getSlug());
        return view(comments.findById(c.getId()).orElseThrow(), user.id());
    }

    @Transactional
    public CommentView update(AuthUser user, Long id, CommentRequest req) {
        Comment c = comments.findById(id).orElseThrow(() -> ApiException.notFound("Comment"));
        if (!c.getUser().getId().equals(user.id())) {
            throw ApiException.forbidden("You can only edit your own comments");
        }
        if (c.isHidden()) {
            throw ApiException.forbidden("This comment was hidden by a moderator and can no longer be edited");
        }
        c.setBody(cleanBody(req.body()));
        c.setEdited(true);
        comments.saveAndFlush(c);
        return view(c, user.id());
    }

    /** Owners delete their own comments; admins may delete any comment. */
    @Transactional
    public void delete(AuthUser user, Long id) {
        Comment c = comments.findById(id).orElseThrow(() -> ApiException.notFound("Comment"));
        if (!c.getUser().getId().equals(user.id()) && !user.isAdmin()) {
            throw ApiException.forbidden("You can only delete your own comments");
        }
        comments.delete(c);
    }

    /** Admin moderation. */
    @Transactional
    public CommentView setHidden(Long id, boolean hidden, Long adminId) {
        Comment c = comments.findById(id).orElseThrow(() -> ApiException.notFound("Comment"));
        c.setHidden(hidden);
        if (hidden) {
            notifications.notify(c.getUser(), adminId, NotificationType.MODERATION,
                    "Your comment on \"" + c.getRecipe().getTitle() + "\" was hidden by a moderator.",
                    "/recipes/" + c.getRecipe().getSlug());
        }
        return view(c, adminId);
    }

    private static String cleanBody(String body) {
        String s = Text.clean(body);
        if (s == null || s.isEmpty()) throw ApiException.badRequest("Comment cannot be empty");
        if (s.length() > MAX_LENGTH) throw ApiException.badRequest("Comment must be at most 1000 characters");
        return s;
    }

    private Recipe visibleRecipe(Long recipeId) {
        return recipes.findById(recipeId).filter(Recipe::isPubliclyVisible)
                .orElseThrow(() -> ApiException.notFound("Recipe"));
    }

    private static CommentView view(Comment c, Long viewerId) {
        return new CommentView(c.getId(), c.getRecipe().getId(), c.getBody(), AuthorSummary.from(c.getUser()),
                c.isEdited(), c.isHidden(), c.getCreatedAt(), c.getUpdatedAt(),
                viewerId != null && viewerId.equals(c.getUser().getId()));
    }
}
