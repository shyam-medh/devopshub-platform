package com.devopshub.auth.dto;

import com.devopshub.auth.entity.TeamMembership;
import com.devopshub.auth.entity.TeamRole;

public record MemberResponse(Long userId, String username, TeamRole role) {

    public static MemberResponse from(TeamMembership m) {
        return new MemberResponse(m.getUser().getId(), m.getUser().getUsername(), m.getRole());
    }
}
