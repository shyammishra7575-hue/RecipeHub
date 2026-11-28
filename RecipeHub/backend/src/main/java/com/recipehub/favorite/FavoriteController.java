package com.recipehub.favorite;

import com.recipehub.common.PageResponse;
import com.recipehub.recipe.RecipeDtos.RecipeSummary;
import com.recipehub.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@Validated
@Tag(name = "Favorites")
public class FavoriteController {
    private final FavoriteService service;

    public FavoriteController(FavoriteService service) {
        this.service = service;
    }

    @GetMapping("/favorites")
    @Operation(summary = "The current user's saved recipes")
    public PageResponse<RecipeSummary> list(@RequestParam(defaultValue = "0") @Min(0) int page,
                                            @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size) {
        return service.list(CurrentUser.require().id(), page, size);
    }

    @PutMapping("/recipes/{id}/favorite")
    @Operation(summary = "Save a recipe (idempotent)")
    public FavoriteService.FavoriteState add(@PathVariable Long id) {
        return service.add(CurrentUser.require(), id);
    }

    @DeleteMapping("/recipes/{id}/favorite")
    @Operation(summary = "Remove a saved recipe (idempotent)")
    public FavoriteService.FavoriteState remove(@PathVariable Long id) {
        return service.remove(CurrentUser.require(), id);
    }
}
