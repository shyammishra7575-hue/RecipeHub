package com.recipehub.security;

import com.recipehub.user.Role;
import com.recipehub.user.User;

/** Minimal authenticated-user principal stored in the SecurityContext (no password data). */
public record AuthUser(Long id, String email, String displayName, Role role) {
    public static AuthUser from(User u) {
        return new AuthUser(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole());
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
