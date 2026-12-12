package com.devopshub.environment.dto;

import com.devopshub.environment.entity.EnvironmentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EnvironmentRequest(
        @NotNull EnvironmentType type,
        @NotBlank @Size(max = 255) @Pattern(regexp = "^https?://\\S+$", message = "must be an http(s) URL") String serverUrl,
        @Size(max = 200) @Pattern(regexp = "^/\\S*$", message = "must start with '/'") String healthCheckPath) {
}
