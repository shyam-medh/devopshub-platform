package com.devopshub.auth.dto;

import com.devopshub.auth.entity.TeamRole;
import jakarta.validation.constraints.NotNull;

public record MemberRequest(@NotNull Long userId, TeamRole role) {
}
