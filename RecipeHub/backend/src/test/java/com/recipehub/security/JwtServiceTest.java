package com.recipehub.security;

import com.recipehub.config.AppProperties;
import com.recipehub.user.Role;
import com.recipehub.user.User;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {
    static AppProperties props(String secret, Duration ttl) {
        return new AppProperties(new AppProperties.Jwt(secret, ttl, Duration.ofDays(7), "recipehub"),
                new AppProperties.Cookies(false, "Lax"), new AppProperties.Cors(List.of("http://localhost:3000")),
                new AppProperties.Uploads("/tmp", 1024 * 1024), new AppProperties.RateLimit(true, 10, 10, 10),
                new AppProperties.Seed(false, null),
                new AppProperties.Ai(false, "anthropic", "m", null, null, Duration.ofSeconds(5), 1000, 1000));
    }

    private static User user() {
        User u = new User();
        u.setId(42L);
        u.setRole(Role.USER);
        return u;
    }

    @Test
    void issuedTokenRoundTripsToUserId() {
        JwtService jwt = new JwtService(props("0123456789abcdef0123456789abcdef-test", Duration.ofMinutes(15)));
        assertThat(jwt.parseUserId(jwt.createAccessToken(user()))).contains(42L);
    }

    @Test
    void tokensSignedWithAnotherKeyOrExpiredAreRejected() {
        JwtService a = new JwtService(props("0123456789abcdef0123456789abcdef-AAAA", Duration.ofMinutes(15)));
        JwtService b = new JwtService(props("0123456789abcdef0123456789abcdef-BBBB", Duration.ofMinutes(15)));
        assertThat(b.parseUserId(a.createAccessToken(user()))).isEmpty();

        JwtService expired = new JwtService(props("0123456789abcdef0123456789abcdef-test", Duration.ofSeconds(-5)));
        assertThat(expired.parseUserId(expired.createAccessToken(user()))).isEmpty();
        assertThat(a.parseUserId("not-a-jwt")).isEmpty();
    }

    @Test
    void weakOrPlaceholderSecretsFailValidation() {
        assertThat(new AppProperties.Jwt("short", Duration.ofMinutes(1), Duration.ofDays(1), "x").isSecretStrong()).isFalse();
        assertThat(new AppProperties.Jwt("CHANGE_ME_CHANGE_ME_CHANGE_ME_CHANGE_ME", Duration.ofMinutes(1), Duration.ofDays(1), "x")
                .isSecretStrong()).isFalse();
        assertThat(new AppProperties.Ai(true, "anthropic", "m", "", null, Duration.ofSeconds(5), 1000, 1000)
                .isKeyPresentWhenEnabled()).as("AI enabled without key must fail fast").isFalse();
        assertThat(new AppProperties.Cookies(false, "None").isSameSiteValid()).isFalse();
        assertThat(new AppProperties.Cors(List.of("*")).isNoWildcard()).isFalse();
    }
}
