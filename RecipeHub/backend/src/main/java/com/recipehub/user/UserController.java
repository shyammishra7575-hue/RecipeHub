package com.recipehub.user;

import com.recipehub.common.PageResponse;
import com.recipehub.recipe.RecipeDtos.RecipeSummary;
import com.recipehub.recipe.RecipeService;
import com.recipehub.security.CurrentUser;
import com.recipehub.user.UserDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
@Validated
@Tag(name = "Users")
public class UserController {
    private final UserService users;
    private final RecipeService recipes;

    public UserController(UserService users, RecipeService recipes) {
        this.users = users;
        this.recipes = recipes;
    }

    @GetMapping("/me")
    public MeResponse me() {
        return users.me(CurrentUser.require().id());
    }

    @PutMapping("/me")
    @Operation(summary = "Update the current user's profile")
    public MeResponse updateMe(@Valid @RequestBody UpdateProfileRequest req) {
        return users.updateProfile(CurrentUser.require().id(), req);
    }

    @PutMapping("/me/password")
    @Operation(summary = "Change password (signs out other sessions)")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        users.changePassword(CurrentUser.require().id(), req);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Public profile")
    public PublicProfile profile(@PathVariable Long id) {
        return users.publicProfile(id);
    }

    @GetMapping("/{id}/recipes")
    @Operation(summary = "Published recipes by a user")
    public PageResponse<RecipeSummary> userRecipes(@PathVariable Long id,
                                                   @RequestParam(defaultValue = "0") @Min(0) int page,
                                                   @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size) {
        return recipes.publishedByAuthor(id, page, size);
    }
}
