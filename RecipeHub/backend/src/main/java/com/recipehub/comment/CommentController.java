package com.recipehub.comment;

import com.recipehub.comment.CommentService.*;
import com.recipehub.common.PageResponse;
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
@Tag(name = "Comments")
public class CommentController {
    private final CommentService service;

    public CommentController(CommentService service) {
        this.service = service;
    }

    @GetMapping("/recipes/{recipeId}/comments")
    public PageResponse<CommentView> list(@PathVariable Long recipeId,
                                          @RequestParam(defaultValue = "0") @Min(0) int page,
                                          @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.list(recipeId, CurrentUser.get().orElse(null), page, size);
    }

    @PostMapping("/recipes/{recipeId}/comments")
    public ResponseEntity<CommentView> create(@PathVariable Long recipeId, @Valid @RequestBody CommentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(CurrentUser.require(), recipeId, req));
    }

    @PutMapping("/comments/{id}")
    public CommentView update(@PathVariable Long id, @Valid @RequestBody CommentRequest req) {
        return service.update(CurrentUser.require(), id, req);
    }

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(CurrentUser.require(), id);
    }
}
