package com.devopshub.common.security;

import com.devopshub.common.error.DevOpsHubException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * Access to the authenticated caller from service-layer code.
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Optional<AuthenticatedUser> get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    /** The caller's raw bearer token (for forwarding to other services), if the request carried one. */
    public static Optional<String> bearerToken() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getCredentials() instanceof String token ? Optional.of(token) : Optional.empty();
    }

    public static AuthenticatedUser require() {
        return get().orElseThrow(() -> DevOpsHubException.unauthorized("Authentication is required"));
    }
}
