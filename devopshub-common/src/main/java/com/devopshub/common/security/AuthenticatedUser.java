package com.devopshub.common.security;

import java.util.List;

/**
 * The caller identity carried inside a validated JWT. Available in controllers via
 * {@code @AuthenticationPrincipal AuthenticatedUser user} or {@link CurrentUser#require()}.
 *
 * @param id               user id from auth-service
 * @param username         login name
 * @param role             global role: ADMIN or USER
 * @param teamIds          ids of all teams the user belongs to
 * @param maintainerTeamIds ids of teams where the user is a MAINTAINER
 */
public record AuthenticatedUser(Long id, String username, String role, List<Long> teamIds, List<Long> maintainerTeamIds) {

    public AuthenticatedUser {
        teamIds = teamIds == null ? List.of() : List.copyOf(teamIds);
        maintainerTeamIds = maintainerTeamIds == null ? List.of() : List.copyOf(maintainerTeamIds);
    }

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isMemberOf(Long teamId) {
        return teamId != null && teamIds.contains(teamId);
    }

    public boolean isMaintainerOf(Long teamId) {
        return teamId != null && maintainerTeamIds.contains(teamId);
    }
}
