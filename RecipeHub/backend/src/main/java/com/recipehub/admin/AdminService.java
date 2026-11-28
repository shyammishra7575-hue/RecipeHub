package com.recipehub.admin;

import com.recipehub.auth.AuthService;
import com.recipehub.comment.CommentRepository;
import com.recipehub.common.ApiException;
import com.recipehub.common.PageResponse;
import com.recipehub.common.Text;
import com.recipehub.recipe.Recipe;
import com.recipehub.recipe.RecipeDtos.RecipeSummary;
import com.recipehub.recipe.RecipeRepository;
import com.recipehub.recipe.RecipeService;
import com.recipehub.recipe.RecipeStatus;
import com.recipehub.report.ReportRepository;
import com.recipehub.report.ReportStatus;
import com.recipehub.review.ReviewRepository;
import com.recipehub.security.AuthUser;
import com.recipehub.user.Role;
import com.recipehub.user.User;
import com.recipehub.user.UserDtos.AdminUserUpdate;
import com.recipehub.user.UserDtos.AdminUserView;
import com.recipehub.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {
    private final UserRepository users;
    private final RecipeRepository recipes;
    private final ReviewRepository reviews;
    private final CommentRepository comments;
    private final ReportRepository reports;
    private final RecipeService recipeService;
    private final AuthService authService;

    public AdminService(UserRepository users, RecipeRepository recipes, ReviewRepository reviews,
                        CommentRepository comments, ReportRepository reports, RecipeService recipeService,
                        AuthService authService) {
        this.users = users;
        this.recipes = recipes;
        this.reviews = reviews;
        this.comments = comments;
        this.reports = reports;
        this.recipeService = recipeService;
        this.authService = authService;
    }

    public record Stats(long users, long admins, long recipes, long publishedRecipes, long hiddenRecipes,
                        long reviews, long comments, long hiddenComments, long openReports) {}

    @Transactional(readOnly = true)
    public Stats stats() {
        return new Stats(users.count(), users.countByRole(Role.ADMIN), recipes.count(),
                recipes.countByStatusAndHidden(RecipeStatus.PUBLISHED, false), recipes.countByHidden(true),
                reviews.count(), comments.count(), comments.countByHidden(true),
                reports.countByStatus(ReportStatus.OPEN));
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserView> listUsers(String q, int page, int size) {
        String pattern = q == null || q.isBlank() ? null : Text.likeContains(q.trim());
        return PageResponse.of(users.search(pattern, PageRequest.of(page, size, Sort.by("id"))), AdminUserView::from);
    }

    @Transactional
    public AdminUserView updateUser(AuthUser admin, Long id, AdminUserUpdate req) {
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
        if (u.getId().equals(admin.id())) {
            throw ApiException.badRequest("You cannot change your own role or status");
        }
        if (req.role() != null) u.setRole(req.role());
        if (req.enabled() != null) {
            u.setEnabled(req.enabled());
            if (!req.enabled()) authService.revokeAllSessions(u.getId());
        }
        return AdminUserView.from(u);
    }

    @Transactional(readOnly = true)
    public PageResponse<RecipeSummary> listRecipes(Boolean hidden, int page, int size) {
        Page<Recipe> p = hidden == null
                ? recipes.findAll(PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"))))
                : recipes.findAll((root, q, cb) -> cb.equal(root.get("hidden"), hidden),
                PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"))));
        return PageResponse.ofList(p, recipeService.toSummaries(p.getContent()));
    }
}
