package com.recipehub.admin;

import com.recipehub.comment.CommentService;
import com.recipehub.common.PageResponse;
import com.recipehub.recipe.RecipeDtos.RecipeSummary;
import com.recipehub.recipe.RecipeService;
import com.recipehub.report.ReportService;
import com.recipehub.report.ReportStatus;
import com.recipehub.security.CurrentUser;
import com.recipehub.user.UserDtos.AdminUserUpdate;
import com.recipehub.user.UserDtos.AdminUserView;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** Moderation API. Protected twice: URL rule in SecurityConfig and method-level @PreAuthorize. */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@Validated
@Tag(name = "Admin")
public class AdminController {
    private final AdminService admin;
    private final RecipeService recipes;
    private final CommentService comments;
    private final ReportService reports;

    public AdminController(AdminService admin, RecipeService recipes, CommentService comments, ReportService reports) {
        this.admin = admin;
        this.recipes = recipes;
        this.comments = comments;
        this.reports = reports;
    }

    public record VisibilityRequest(@NotNull Boolean hidden, @Size(max = 300) String reason) {}

    @GetMapping("/stats")
    public AdminService.Stats stats() {
        return admin.stats();
    }

    @GetMapping("/users")
    public PageResponse<AdminUserView> users(@RequestParam(required = false) @Size(max = 100) String q,
                                             @RequestParam(defaultValue = "0") @Min(0) int page,
                                             @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return admin.listUsers(q, page, size);
    }

    @PatchMapping("/users/{id}")
    public AdminUserView updateUser(@PathVariable Long id, @RequestBody AdminUserUpdate req) {
        return admin.updateUser(CurrentUser.require(), id, req);
    }

    @GetMapping("/recipes")
    public PageResponse<RecipeSummary> recipes(@RequestParam(required = false) Boolean hidden,
                                               @RequestParam(defaultValue = "0") @Min(0) int page,
                                               @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return admin.listRecipes(hidden, page, size);
    }

    @PatchMapping("/recipes/{id}/visibility")
    public RecipeSummary recipeVisibility(@PathVariable Long id, @Valid @RequestBody VisibilityRequest req) {
        return recipes.setHidden(id, req.hidden(), req.reason(), CurrentUser.require().id());
    }

    @PatchMapping("/comments/{id}/visibility")
    public CommentService.CommentView commentVisibility(@PathVariable Long id, @Valid @RequestBody VisibilityRequest req) {
        return comments.setHidden(id, req.hidden(), CurrentUser.require().id());
    }

    @GetMapping("/reports")
    public PageResponse<ReportService.ReportView> reports(@RequestParam(required = false) ReportStatus status,
                                                          @RequestParam(defaultValue = "0") @Min(0) int page,
                                                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return reports.list(status, page, size);
    }

    @PostMapping("/reports/{id}/resolve")
    public ReportService.ReportView resolve(@PathVariable Long id, @Valid @RequestBody ReportService.ResolveRequest req) {
        return reports.resolve(CurrentUser.require(), id, req);
    }
}
