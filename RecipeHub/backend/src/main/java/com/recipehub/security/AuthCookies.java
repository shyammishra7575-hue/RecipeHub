package com.recipehub.security;

import com.recipehub.config.AppProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

/**
 * Builds the HttpOnly authentication cookies. The access token is sent to /api only and the
 * refresh token only to /api/v1/auth, so it never accompanies ordinary API calls.
 */
@Component
public class AuthCookies {
    public static final String ACCESS = "rh_access";
    public static final String REFRESH = "rh_refresh";
    public static final String REFRESH_PATH = "/api/v1/auth";

    private final AppProperties props;

    public AuthCookies(AppProperties props) {
        this.props = props;
    }

    public ResponseCookie access(String token) {
        return build(ACCESS, token, "/api", props.jwt().accessTokenTtl());
    }

    public ResponseCookie refresh(String token) {
        return build(REFRESH, token, REFRESH_PATH, props.jwt().refreshTokenTtl());
    }

    public ResponseCookie clearAccess() {
        return build(ACCESS, "", "/api", Duration.ZERO);
    }

    public ResponseCookie clearRefresh() {
        return build(REFRESH, "", REFRESH_PATH, Duration.ZERO);
    }

    private ResponseCookie build(String name, String value, String path, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(props.cookies().secure())
                .sameSite(props.cookies().sameSite())
                .path(path)
                .maxAge(maxAge)
                .build();
    }

    public static Optional<String> read(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return Optional.empty();
        return Arrays.stream(cookies).filter(c -> name.equals(c.getName())).map(Cookie::getValue)
                .filter(v -> v != null && !v.isBlank()).findFirst();
    }
}
