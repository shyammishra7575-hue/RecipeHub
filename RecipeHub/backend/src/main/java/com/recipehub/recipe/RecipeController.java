package com.recipehub.recipe;

import com.recipehub.common.PageResponse;
import com.recipehub.recipe.RecipeDtos.*;
import com.recipehub.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/recipes")
@Validated
@Tag(name = "Recipes")
public class RecipeController {
    private final RecipeService service;

    public RecipeController(RecipeService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Search published recipes",
            description = "All filters are combined with AND. Multi-value params accept repeated or comma-separated values.")
    public PageResponse<RecipeSummary> search(
            @RequestParam(required = false) @Size(max = 100) String q,
            @Parameter(description = "Recipe must contain all of these ingredients")
            @RequestParam(required = false) @Size(max = 10) List<@Size(max = 40) String> ingredients,
            @RequestParam(required = false) Set<Cuisine> cuisine,
            @RequestParam(required = false) Set<Category> category,
            @RequestParam(required = false) Set<DietaryTag> diet,
            @RequestParam(required = false) Set<Difficulty> difficulty,
            @RequestParam(required = false) @Min(1) @Max(2880) Integer maxMinutes,
            @RequestParam(defaultValue = "NEWEST") SortOption sort,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
            @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size) {
        return service.search(new RecipeService.SearchCriteria(q, ingredients, cuisine, category, diet, difficulty,
                maxMinutes, sort), page, size);
    }

    @GetMapping("/mine")
    @Operation(summary = "Recipes authored by the current user, including drafts")
    public PageResponse<RecipeSummary> mine(@RequestParam(defaultValue = "0") @Min(0) int page,
                                            @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size) {
        return service.mine(CurrentUser.require().id(), page, size);
    }

    @GetMapping("/recommendations")
    @Operation(summary = "Personalised (rule-based) recommendations; top-rated when signed out")
    public RecipeService.RecommendationResponse recommendations(
            @RequestParam(defaultValue = "8") @Min(1) @Max(24) int limit) {
        return service.recommendations(limit);
    }

    @GetMapping("/{id:\\d+}")
    public RecipeDetail get(@PathVariable Long id) {
        return service.getById(id);
    }

    @GetMapping("/slug/{slug}")
    public RecipeDetail getBySlug(@PathVariable @Size(max = 160) String slug) {
        return service.getBySlug(slug);
    }

    @GetMapping("/{id:\\d+}/related")
    public List<RecipeSummary> related(@PathVariable Long id,
                                       @RequestParam(defaultValue = "4") @Min(1) @Max(12) int limit) {
        return service.related(id, limit);
    }

    @PostMapping
    @Operation(summary = "Create a recipe (status DRAFT unless PUBLISHED is requested)")
    public ResponseEntity<RecipeDetail> create(@Valid @RequestBody RecipeRequest req) {
        RecipeDetail created = service.create(CurrentUser.require().id(), req);
        return ResponseEntity.created(URI.create("/api/v1/recipes/" + created.id())).body(created);
    }

    @PutMapping("/{id:\\d+}")
    @Operation(summary = "Replace a recipe (author only)")
    public RecipeDetail replace(@PathVariable Long id, @Valid @RequestBody RecipeRequest req) {
        return service.replace(id, req);
    }

    @PatchMapping("/{id:\\d+}")
    @Operation(summary = "Partially update a recipe; omitted fields are preserved (author only)")
    public RecipeDetail patch(@PathVariable Long id, @Valid @RequestBody RecipePatch req) {
        return service.patch(id, req);
    }

    @PostMapping("/{id:\\d+}/publish")
    public RecipeDetail publish(@PathVariable Long id) {
        return service.setStatus(id, RecipeStatus.PUBLISHED);
    }

    @PostMapping("/{id:\\d+}/unpublish")
    public RecipeDetail unpublish(@PathVariable Long id) {
        return service.setStatus(id, RecipeStatus.DRAFT);
    }

    @DeleteMapping("/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a recipe (author, or admin for moderation)")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
