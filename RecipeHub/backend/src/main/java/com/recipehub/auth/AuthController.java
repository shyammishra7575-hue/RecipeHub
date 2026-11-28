package com.recipehub.auth;

import com.recipehub.security.AuthCookies;
import com.recipehub.security.CurrentUser;
import com.recipehub.security.JwtService;
import com.recipehub.user.UserDtos.MeResponse;
import com.recipehub.user.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication")
public class AuthController {
    private final AuthService auth;
    private final AuthCookies cookies;
    private final JwtService jwt;
    private final UserService userService;

    public AuthController(AuthService auth, AuthCookies cookies, JwtService jwt, UserService userService) {
        this.auth = auth;
        this.cookies = cookies;
        this.jwt = jwt;
        this.userService = userService;
    }

    @GetMapping("/csrf")
    @Operation(summary = "Issue the XSRF-TOKEN cookie needed for state-changing requests")
    public AuthDtos.CsrfResponse csrf(CsrfToken token) {
        return new AuthDtos.CsrfResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/register")
    @Operation(summary = "Create an account and sign in")
    public ResponseEntity<AuthDtos.AuthResponse> register(@Valid @RequestBody AuthDtos.RegisterRequest req) {
        return withCookies(HttpStatus.CREATED, auth.register(req));
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in with email and password")
    public ResponseEntity<AuthDtos.AuthResponse> login(@Valid @RequestBody AuthDtos.LoginRequest req) {
        return withCookies(HttpStatus.OK, auth.login(req));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate the refresh token and issue a new access token")
    public ResponseEntity<AuthDtos.AuthResponse> refresh(HttpServletRequest request) {
        try {
            return withCookies(HttpStatus.OK, auth.refresh(AuthCookies.read(request, AuthCookies.REFRESH).orElse(null)));
        } catch (RuntimeException e) {
            // Clear stale cookies so the browser stops retrying with them.
            throw new CookieClearingException(e, cookies);
        }
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke the current session and clear cookies")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        auth.logout(AuthCookies.read(request, AuthCookies.REFRESH).orElse(null));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.clearAccess().toString())
                .header(HttpHeaders.SET_COOKIE, cookies.clearRefresh().toString())
                .build();
    }

    @GetMapping("/me")
    @Operation(summary = "Current signed-in user")
    public MeResponse me() {
        return userService.me(CurrentUser.require().id());
    }

    private ResponseEntity<AuthDtos.AuthResponse> withCookies(HttpStatus status, AuthService.Session s) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookies.access(s.accessToken()).toString())
                .header(HttpHeaders.SET_COOKIE, cookies.refresh(s.refreshToken()).toString())
                .body(new AuthDtos.AuthResponse(MeResponse.from(s.user()), jwt.accessTokenSeconds()));
    }
}
