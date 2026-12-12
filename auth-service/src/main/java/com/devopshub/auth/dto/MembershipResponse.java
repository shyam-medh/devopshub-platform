package com.devopshub.auth.dto;

import com.devopshub.auth.entity.TeamMembership;
import com.devopshub.auth.entity.TeamRole;

public record MembershipResponse(Long teamId, String teamName, TeamRole role) {

    public static MembershipResponse from(TeamMembership m) {
        return new MembershipResponse(m.getTeam().getId(), m.getTeam().getName(), m.getRole());
    }
}
