package com.recipehub.review;

import com.recipehub.common.PageResponse;
import com.recipehub.review.ReviewService.*;
import com.recipehub.security.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@Validated
@Tag(name = "Reviews")
public class ReviewController {
    private final ReviewService service;

    public ReviewController(ReviewService service) {
        this.service = service;
    }

    @GetMapping("/recipes/{recipeId}/reviews")
    public PageResponse<ReviewView> list(@PathVariable Long recipeId,
                                         @RequestParam(defaultValue = "0") @Min(0) int page,
                                         @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return service.list(recipeId, CurrentUser.idOrNull(), page, size);
    }

    @GetMapping("/recipes/{recipeId}/reviews/stats")
    public RatingStats stats(@PathVariable Long recipeId) {
        return service.stats(recipeId);
    }

    @PostMapping("/recipes/{recipeId}/reviews")
    public ResponseEntity<ReviewMutationResult> create(@PathVariable Long recipeId,
                                                       @Valid @RequestBody ReviewRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(CurrentUser.require(), recipeId, req));
    }

    @PutMapping("/reviews/{id}")
    public ReviewMutationResult update(@PathVariable Long id, @Valid @RequestBody ReviewRequest req) {
        return service.update(CurrentUser.require(), id, req);
    }

    @DeleteMapping("/reviews/{id}")
    public RatingStats delete(@PathVariable Long id) {
        return service.delete(CurrentUser.require(), id);
    }
}
