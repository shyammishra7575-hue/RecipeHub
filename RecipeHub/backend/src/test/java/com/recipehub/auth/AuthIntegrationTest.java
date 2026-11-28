package com.recipehub.auth;

import com.recipehub.support.IntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Arrays;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthIntegrationTest extends IntegrationTest {

    private Map<String, String> registration(String email, String password, String confirm) {
        return Map.of("email", email, "displayName", "Test Cook", "password", password, "confirmPassword", confirm);
    }

    @Test
    void registerCreatesUserWithBcryptHashAndSetsHttpOnlyCookies() throws Exception {
        MvcResult res = mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(registration("New.User@Test.local", PASSWORD, PASSWORD))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.email").value("new.user@test.local"))
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn();

        Cookie access = res.getResponse().getCookie("rh_access");
        Cookie refresh = res.getResponse().getCookie("rh_refresh");
        assertThat(access).isNotNull();
        assertThat(access.isHttpOnly()).isTrue();
        assertThat(access.getPath()).isEqualTo("/api");
        assertThat(refresh).isNotNull();
        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(refresh.getPath()).isEqualTo("/api/v1/auth");

        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE email = 'new.user@test.local'", String.class);
        assertThat(hash).startsWith("$2").doesNotContain(PASSWORD);
        String storedRefresh = jdbc.queryForObject("SELECT token_hash FROM refresh_tokens LIMIT 1", String.class);
        assertThat(storedRefresh).isNotEqualTo(refresh.getValue()).hasSize(64); // only the SHA-256 is stored
    }

    @Test
    void duplicateEmailIsRejectedCaseInsensitively() throws Exception {
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body(registration("dup@test.local", PASSWORD, PASSWORD)))).andExpect(status().isCreated());
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(registration("DUP@test.local", PASSWORD, PASSWORD))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("already exists")));
    }

    @Test
    void weakPasswordAndMismatchedConfirmationAreRejected() throws Exception {
        mvc.perform(post("/api/v1/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(registration("weak@test.local", "password", "different"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItems("password", "passwordConfirmed")));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isZero();
    }

    @Test
    void loginSucceedsWithCorrectPasswordAndFailsGenerically() throws Exception {
        TestUser u = register("Login User");
        mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", u.email(), "password", PASSWORD))))
                .andExpect(status().isOk()).andExpect(cookie().exists("rh_access"));

        String wrongPassword = mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", u.email(), "password", "Wrong!Pass1"))))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknownUser = mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", "nobody@test.local", "password", "Wrong!Pass1"))))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        // Same message either way: no account enumeration through login.
        assertThat(json.readTree(wrongPassword).get("message").asText())
                .isEqualTo(json.readTree(unknownUser).get("message").asText())
                .isEqualTo("Invalid email or password");
    }

    @Test
    void stateChangingRequestsRequireCsrfToken() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", "a@test.local", "password", PASSWORD))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(containsString("CSRF")));
    }

    @Test
    void meRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        TestUser u = register("Me User");
        mvc.perform(as(u, get("/api/v1/auth/me"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(u.email()));
    }

    @Test
    void tamperedAccessTokenIsRejected() throws Exception {
        TestUser u = register("Tamper");
        Cookie access = Arrays.stream(u.cookies()).filter(c -> c.getName().equals("rh_access")).findFirst().orElseThrow();
        Cookie forged = new Cookie("rh_access", access.getValue().substring(0, access.getValue().length() - 3) + "abc");
        mvc.perform(get("/api/v1/auth/me").cookie(forged)).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotatesTokenAndDetectsReuse() throws Exception {
        TestUser u = register("Refresher");
        Cookie original = cookieNamed(u.cookies(), "rh_refresh");

        MvcResult first = mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(original))
                .andExpect(status().isOk()).andExpect(cookie().exists("rh_access")).andReturn();
        Cookie rotated = first.getResponse().getCookie("rh_refresh");
        assertThat(rotated.getValue()).isNotEqualTo(original.getValue());

        // Replaying the old token is treated as theft: rejected AND the whole family is revoked.
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(original))
                .andExpect(status().isUnauthorized())
                .andExpect(cookie().maxAge("rh_refresh", 0));
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(rotated))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesRefreshTokenAndClearsCookies() throws Exception {
        TestUser u = register("Leaver");
        Cookie refresh = cookieNamed(u.cookies(), "rh_refresh");
        mvc.perform(post("/api/v1/auth/logout").with(csrf()).cookie(refresh))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("rh_access", 0))
                .andExpect(cookie().maxAge("rh_refresh", 0));
        mvc.perform(post("/api/v1/auth/refresh").with(csrf()).cookie(refresh)).andExpect(status().isUnauthorized());
    }

    @Test
    void disabledUserIsLockedOutImmediately() throws Exception {
        TestUser u = register("Disabled");
        jdbc.update("UPDATE users SET enabled = false WHERE id = ?", u.id());
        mvc.perform(as(u, get("/api/v1/auth/me"))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("email", u.email(), "password", PASSWORD)))).andExpect(status().isUnauthorized());
    }

    @Test
    void changePasswordRequiresCurrentPassword() throws Exception {
        TestUser u = register("Changer");
        mvc.perform(as(u, put("/api/v1/users/me/password")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("currentPassword", "nope", "newPassword", "N3w!Password", "confirmPassword", "N3w!Password"))))
                .andExpect(status().isBadRequest());
        mvc.perform(as(u, put("/api/v1/users/me/password")).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("currentPassword", PASSWORD, "newPassword", "N3w!Password", "confirmPassword", "N3w!Password"))))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("email", u.email(), "password", "N3w!Password")))).andExpect(status().isOk());
    }

    private static Cookie cookieNamed(Cookie[] cookies, String name) {
        return Arrays.stream(cookies).filter(c -> c.getName().equals(name)).findFirst().orElseThrow();
    }
}
