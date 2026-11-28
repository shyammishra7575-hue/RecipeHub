package com.recipehub.user;

import com.recipehub.auth.RefreshTokenRepository;
import com.recipehub.common.ApiException;
import com.recipehub.common.Text;
import com.recipehub.recipe.RecipeRepository;
import com.recipehub.user.UserDtos.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class UserService {
    private final UserRepository users;
    private final RecipeRepository recipes;
    private final PasswordEncoder encoder;
    private final RefreshTokenRepository refreshTokens;

    public UserService(UserRepository users, RecipeRepository recipes, PasswordEncoder encoder,
                       RefreshTokenRepository refreshTokens) {
        this.users = users;
        this.recipes = recipes;
        this.encoder = encoder;
        this.refreshTokens = refreshTokens;
    }

    @Transactional(readOnly = true)
    public MeResponse me(Long id) {
        return MeResponse.from(get(id));
    }

    @Transactional
    public MeResponse updateProfile(Long id, UpdateProfileRequest req) {
        User u = get(id);
        u.setDisplayName(Text.clean(req.displayName()));
        u.setBio(Text.cleanToNull(req.bio()));
        u.setAvatarUrl(Text.cleanToNull(req.avatarUrl()));
        return MeResponse.from(u);
    }

    /** Changes the password and signs out every other session. */
    @Transactional
    public void changePassword(Long id, ChangePasswordRequest req) {
        User u = get(id);
        if (!encoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        u.setPasswordHash(encoder.encode(req.newPassword()));
        refreshTokens.revokeAllForUser(id, Instant.now());
    }

    @Transactional(readOnly = true)
    public PublicProfile publicProfile(Long id) {
        User u = users.findById(id).filter(User::isEnabled).orElseThrow(() -> ApiException.notFound("User"));
        return new PublicProfile(u.getId(), u.getDisplayName(), u.getBio(), u.getAvatarUrl(), u.getCreatedAt(),
                recipes.countPublicByAuthor(u.getId()));
    }

    private User get(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
    }
}
