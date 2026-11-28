package com.recipehub.auth;

import com.recipehub.common.ApiException;
import com.recipehub.common.Text;
import com.recipehub.config.AppProperties;
import com.recipehub.security.JwtService;
import com.recipehub.user.Role;
import com.recipehub.user.User;
import com.recipehub.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * Registration, login and session renewal.
 *
 * <p>Session strategy: a 15-minute JWT access token plus a 7-day opaque refresh token, both in
 * HttpOnly cookies. Refresh tokens are single use: each refresh revokes the presented token and
 * issues a new one in the same "family". Presenting an already-revoked token is treated as theft
 * and revokes the whole family, forcing a new login.</p>
 */
@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final AppProperties props;
    private final SecureRandom random = new SecureRandom();
    /** Used to keep login timing similar whether or not the email exists. */
    private final String dummyHash;

    public AuthService(UserRepository users, RefreshTokenRepository refreshTokens, PasswordEncoder encoder,
                       JwtService jwt, AppProperties props) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.jwt = jwt;
        this.props = props;
        this.dummyHash = encoder.encode(UUID.randomUUID().toString());
    }

    /** Result of a successful authentication: the user plus fresh tokens for the cookies. */
    public record Session(User user, String accessToken, String refreshToken) {}

    @Transactional
    public Session register(AuthDtos.RegisterRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        User user = new User();
        user.setEmail(email);
        user.setDisplayName(Text.clean(req.displayName()));
        user.setPasswordHash(encoder.encode(req.password()));
        user.setRole(Role.USER);
        users.save(user);
        log.info("New user registered: id={}", user.getId());
        return issue(user, UUID.randomUUID());
    }

    @Transactional
    public Session login(AuthDtos.LoginRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        User user = users.findByEmail(email).orElse(null);
        if (user == null) {
            encoder.matches(req.password(), dummyHash);
            throw ApiException.unauthorized("Invalid email or password");
        }
        if (!encoder.matches(req.password(), user.getPasswordHash()) || !user.isEnabled()) {
            throw ApiException.unauthorized("Invalid email or password");
        }
        return issue(user, UUID.randomUUID());
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Session refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw ApiException.unauthorized("Session expired. Please sign in again.");
        }
        Instant now = Instant.now();
        RefreshToken token = refreshTokens.findByTokenHash(hash(rawRefreshToken))
                .orElseThrow(() -> ApiException.unauthorized("Session expired. Please sign in again."));
        if (token.getRevokedAt() != null) {
            // Reuse of a rotated token: assume it was stolen and kill the whole session family.
            refreshTokens.revokeFamily(token.getFamilyId(), now);
            log.warn("Refresh token reuse detected for user id={}; session family revoked", token.getUser().getId());
            throw ApiException.unauthorized("Session expired. Please sign in again.");
        }
        if (!token.isActive(now) || !token.getUser().isEnabled()) {
            token.setRevokedAt(now);
            throw ApiException.unauthorized("Session expired. Please sign in again.");
        }
        token.setRevokedAt(now);
        return issue(token.getUser(), token.getFamilyId());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) return;
        refreshTokens.findByTokenHash(hash(rawRefreshToken))
                .ifPresent(t -> refreshTokens.revokeFamily(t.getFamilyId(), Instant.now()));
    }

    @Transactional
    public void revokeAllSessions(Long userId) {
        refreshTokens.revokeAllForUser(userId, Instant.now());
    }

    @Scheduled(cron = "0 17 3 * * *")
    @Transactional
    public void purgeExpiredTokens() {
        int n = refreshTokens.deleteExpired(Instant.now().minus(Duration.ofDays(1)));
        if (n > 0) log.info("Purged {} expired refresh tokens", n);
    }

    private Session issue(User user, UUID family) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken rt = new RefreshToken();
        rt.setUser(user);
        rt.setTokenHash(hash(raw));
        rt.setFamilyId(family);
        rt.setExpiresAt(Instant.now().plus(props.jwt().refreshTokenTtl()));
        refreshTokens.save(rt);
        return new Session(user, jwt.createAccessToken(user), raw);
    }

    static String hash(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
