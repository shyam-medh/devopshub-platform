package com.devopshub.catalog.dto;

import com.devopshub.catalog.entity.ComponentStatus;
import jakarta.validation.constraints.NotNull;

public record StatusRequest(@NotNull ComponentStatus status) {
}
