package com.devopshub.auth.dto;

import com.devopshub.auth.entity.Role;
import jakarta.validation.constraints.NotNull;

public record RoleUpdateRequest(@NotNull Role role) {
}
