package com.recipehub.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * Strongly typed application settings. Validation failures stop startup with a clear message
 * instead of silently falling back to insecure behaviour.
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @Valid @NotNull Jwt jwt,
        @Valid @NotNull Cookies cookies,
        @Valid @NotNull Cors cors,
        @Valid @NotNull Uploads uploads,
        @Valid @NotNull RateLimit rateLimit,
        @Valid @NotNull Seed seed,
        @Valid @NotNull Ai ai) {

    public record Jwt(
            @NotBlank(message = "JWT_SECRET is not set. Generate one (see README: 'Configure .env') and put it in .env")
            String secret,
            @NotNull Duration accessTokenTtl,
            @NotNull Duration refreshTokenTtl,
            @NotBlank String issuer) {

        @AssertTrue(message = "JWT_SECRET must be at least 32 bytes and must not be the CHANGE_ME placeholder")
        public boolean isSecretStrong() {
            if (secret == null || secret.isBlank()) {
                return true; // reported by @NotBlank
            }
            return secret.getBytes(StandardCharsets.UTF_8).length >= 32 && !secret.contains("CHANGE_ME");
        }
    }

    public record Cookies(boolean secure, @NotBlank String sameSite) {
        @AssertTrue(message = "APP_COOKIE_SAMESITE must be Strict, Lax, or None (None requires APP_COOKIE_SECURE=true)")
        public boolean isSameSiteValid() {
            if (sameSite == null) return true;
            return switch (sameSite) {
                case "Strict", "Lax" -> true;
                case "None" -> secure;
                default -> false;
            };
        }
    }

    public record Cors(@NotNull List<String> allowedOrigins) {
        @AssertTrue(message = "APP_CORS_ALLOWED_ORIGINS must list explicit origins; '*' is not allowed with cookies")
        public boolean isNoWildcard() {
            return allowedOrigins == null || allowedOrigins.stream().noneMatch(o -> o.contains("*"));
        }
    }

    public record Uploads(@NotBlank String dir, @Min(1024) long maxBytes) {}

    public record RateLimit(boolean enabled, @Min(1) int authPerMinute, @Min(1) int aiPerMinute,
                            @Min(1) int uploadPerMinute) {}

    public record Seed(boolean enabled, String demoPassword) {}

    public record Ai(
            boolean enabled,
            @NotBlank String provider,
            @NotBlank String model,
            String apiKey,
            String baseUrl,
            @NotNull Duration timeout,
            @Min(256) long maxOutputTokens,
            @Min(100) int maxInputChars) {

        @AssertTrue(message = "AI_ENABLED=true requires AI_API_KEY to be set (or set AI_ENABLED=false to use the rule-based assistant)")
        public boolean isKeyPresentWhenEnabled() {
            return !enabled || (apiKey != null && !apiKey.isBlank() && !apiKey.contains("CHANGE_ME"));
        }

        @AssertTrue(message = "AI_PROVIDER must be 'anthropic' (the only provider implemented)")
        public boolean isProviderSupported() {
            return !enabled || "anthropic".equalsIgnoreCase(provider);
        }
    }
}
