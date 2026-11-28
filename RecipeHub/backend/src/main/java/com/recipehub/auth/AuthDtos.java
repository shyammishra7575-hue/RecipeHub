package com.recipehub.auth;

import com.recipehub.user.UserDtos.MeResponse;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;

public final class AuthDtos {
    private AuthDtos() {}

    /** Password policy shared by registration and password change. */
    public static final String PASSWORD_REGEX = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,72}$";
    public static final String PASSWORD_MESSAGE =
            "Password must be 8-72 characters and include upper and lower case letters, a number and a symbol";

    public record RegisterRequest(
            @NotBlank @Email(message = "Enter a valid email address") @Size(max = 254) String email,
            @NotBlank @Size(min = 2, max = 50, message = "Display name must be 2-50 characters") String displayName,
            @NotNull @Pattern(regexp = PASSWORD_REGEX, message = PASSWORD_MESSAGE) String password,
            @NotNull String confirmPassword) {

        @JsonIgnore
        @AssertTrue(message = "Passwords do not match")
        public boolean isPasswordConfirmed() {
            return password != null && password.equals(confirmPassword);
        }
    }

    public record LoginRequest(@NotBlank @Email @Size(max = 254) String email,
                               @NotBlank @Size(max = 72) String password) {}

    public record AuthResponse(MeResponse user, long accessTokenExpiresInSeconds) {}

    public record CsrfResponse(String headerName, String token) {}
}
