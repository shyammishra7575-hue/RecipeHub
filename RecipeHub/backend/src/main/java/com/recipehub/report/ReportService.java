package com.recipehub.report;

import com.recipehub.comment.CommentRepository;
import com.recipehub.comment.CommentService;
import com.recipehub.common.ApiException;
import com.recipehub.common.PageResponse;
import com.recipehub.common.Text;
import com.recipehub.recipe.RecipeRepository;
import com.recipehub.recipe.RecipeService;
import com.recipehub.review.ReviewRepository;
import com.recipehub.review.ReviewService;
import com.recipehub.security.AuthUser;
import com.recipehub.user.User;
import com.recipehub.user.UserRepository;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class ReportService {
    private final ReportRepository reports;
    private final UserRepository users;
    private final RecipeRepository recipes;
    private final CommentRepository comments;
    private final ReviewRepository reviews;
    private final RecipeService recipeService;
    private final CommentService commentService;
    private final ReviewService reviewService;

    public ReportService(ReportRepository reports, UserRepository users, RecipeRepository recipes,
                         CommentRepository comments, ReviewRepository reviews, RecipeService recipeService,
                         CommentService commentService, ReviewService reviewService) {
        this.reports = reports;
        this.users = users;
        this.recipes = recipes;
        this.comments = comments;
        this.reviews = reviews;
        this.recipeService = recipeService;
        this.commentService = commentService;
        this.reviewService = reviewService;
    }

    public record ReportRequest(@NotNull ReportTargetType targetType, @NotNull Long targetId,
                                @NotBlank @Size(min = 5, max = 500, message = "Reason must be 5-500 characters") String reason) {}

    public enum Action { DISMISS, HIDE_CONTENT, DELETE_CONTENT }

    public record ResolveRequest(@NotNull Action action, @Size(max = 300) String note) {}

    public record ReportView(Long id, ReportTargetType targetType, Long targetId, String targetPreview,
                             String targetLink, String reason, ReportStatus status, String resolution,
                             String reporterName, Instant createdAt, Instant resolvedAt) {}

    @Transactional
    public ReportView create(AuthUser user, ReportRequest req) {
        if (!targetExists(req.targetType(), req.targetId())) {
            throw ApiException.notFound("Reported content");
        }
        if (reports.existsByReporterIdAndTargetTypeAndTargetIdAndStatus(user.id(), req.targetType(), req.targetId(),
                ReportStatus.OPEN)) {
            throw ApiException.conflict("You have already reported this content. A moderator will review it.");
        }
        Report r = new Report();
        r.setReporter(users.getReferenceById(user.id()));
        r.setTargetType(req.targetType());
        r.setTargetId(req.targetId());
        r.setReason(Text.clean(req.reason()));
        reports.saveAndFlush(r);
        return view(reports.findById(r.getId()).orElseThrow());
    }

    @Transactional(readOnly = true)
    public PageResponse<ReportView> list(ReportStatus status, int page, int size) {
        Page<Report> p = status == null ? reports.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size))
                : reports.findByStatusOrderByCreatedAtDesc(status, PageRequest.of(page, size));
        return PageResponse.of(p, this::view);
    }

    @Transactional
    public ReportView resolve(AuthUser admin, Long id, ResolveRequest req) {
        Report r = reports.findById(id).orElseThrow(() -> ApiException.notFound("Report"));
        if (r.getStatus() != ReportStatus.OPEN) {
            throw ApiException.conflict("This report has already been handled");
        }
        String note = Text.cleanToNull(req.note());
        boolean exists = targetExists(r.getTargetType(), r.getTargetId());
        switch (req.action()) {
            case DISMISS -> r.setStatus(ReportStatus.DISMISSED);
            case HIDE_CONTENT -> {
                if (exists) {
                    switch (r.getTargetType()) {
                        case RECIPE -> recipeService.setHidden(r.getTargetId(), true, note, admin.id());
                        case COMMENT -> commentService.setHidden(r.getTargetId(), true, admin.id());
                        case REVIEW -> reviewService.delete(admin, r.getTargetId()); // reviews have no hidden state
                    }
                }
                r.setStatus(ReportStatus.RESOLVED);
            }
            case DELETE_CONTENT -> {
                if (exists) {
                    switch (r.getTargetType()) {
                        case RECIPE -> {
                            // admin deletion goes through the same permission-checked path
                            recipeService.delete(r.getTargetId());
                        }
                        case COMMENT -> commentService.delete(admin, r.getTargetId());
                        case REVIEW -> reviewService.delete(admin, r.getTargetId());
                    }
                }
                r.setStatus(ReportStatus.RESOLVED);
            }
        }
        r = reports.findById(id).orElseThrow();
        r.setStatus(req.action() == Action.DISMISS ? ReportStatus.DISMISSED : ReportStatus.RESOLVED);
        r.setResolution(req.action().name() + (note == null ? "" : ": " + note));
        User adminRef = users.getReferenceById(admin.id());
        r.setResolvedBy(adminRef);
        r.setResolvedAt(Instant.now());
        return view(r);
    }

    private boolean targetExists(ReportTargetType type, Long id) {
        return switch (type) {
            case RECIPE -> recipes.existsById(id);
            case COMMENT -> comments.existsById(id);
            case REVIEW -> reviews.existsById(id);
        };
    }

    private ReportView view(Report r) {
        String preview = null;
        String link = null;
        switch (r.getTargetType()) {
            case RECIPE -> {
                var rec = recipes.findById(r.getTargetId()).orElse(null);
                if (rec != null) {
                    preview = rec.getTitle();
                    link = "/recipes/" + rec.getSlug();
                }
            }
            case COMMENT -> {
                var c = comments.findById(r.getTargetId()).orElse(null);
                if (c != null) {
                    preview = Text.truncate(c.getBody(), 160);
                    link = "/recipes/" + c.getRecipe().getSlug();
                }
            }
            case REVIEW -> {
                var rv = reviews.findById(r.getTargetId()).orElse(null);
                if (rv != null) {
                    preview = rv.getRating() + "/5" + (rv.getBody() == null ? "" : " - " + Text.truncate(rv.getBody(), 140));
                    link = "/recipes/" + rv.getRecipe().getSlug();
                }
            }
        }
        return new ReportView(r.getId(), r.getTargetType(), r.getTargetId(), preview == null ? "(content deleted)" : preview,
                link, r.getReason(), r.getStatus(), r.getResolution(), r.getReporter().getDisplayName(),
                r.getCreatedAt(), r.getResolvedAt());
    }
}
