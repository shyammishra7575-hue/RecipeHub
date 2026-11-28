package com.recipehub.user;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.recipehub.auth.AuthDtos;
import jakarta.validation.constraints.*;

import java.time.Instant;

public final class UserDtos {
    private UserDtos() {}

    public static final String URL_OR_UPLOAD =
            "^(https?://[^\\s<>\"]{1,490}|/api/v1/images/[a-f0-9-]{36}\\.(jpg|png|webp)|/images/seed/[a-z0-9-]{1,60}\\.svg)$";

    public record MeResponse(Long id, String email, String displayName, String bio, String avatarUrl,
                             Role role, Instant createdAt) {
        public static MeResponse from(User u) {
            return new MeResponse(u.getId(), u.getEmail(), u.getDisplayName(), u.getBio(), u.getAvatarUrl(),
                    u.getRole(), u.getCreatedAt());
        }
    }

    public record PublicProfile(Long id, String displayName, String bio, String avatarUrl, Instant memberSince,
                                long publishedRecipes) {}

    public record AuthorSummary(Long id, String displayName, String avatarUrl) {
        public static AuthorSummary from(User u) {
            return new AuthorSummary(u.getId(), u.getDisplayName(), u.getAvatarUrl());
        }
    }

    public record UpdateProfileRequest(
            @NotBlank @Size(min = 2, max = 50) String displayName,
            @Size(max = 500) String bio,
            @Size(max = 500) @Pattern(regexp = URL_OR_UPLOAD, message = "Avatar must be an http(s) URL or an uploaded image")
            String avatarUrl) {}

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotNull @Pattern(regexp = AuthDtos.PASSWORD_REGEX, message = AuthDtos.PASSWORD_MESSAGE) String newPassword,
            @NotNull String confirmPassword) {
        @JsonIgnore
        @AssertTrue(message = "Passwords do not match")
        public boolean isPasswordConfirmed() {
            return newPassword != null && newPassword.equals(confirmPassword);
        }
    }

    public record AdminUserView(Long id, String email, String displayName, Role role, boolean enabled,
                                Instant createdAt) {
        public static AdminUserView from(User u) {
            return new AdminUserView(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole(), u.isEnabled(),
                    u.getCreatedAt());
        }
    }

    public record AdminUserUpdate(Boolean enabled, Role role) {}
}
