package com.devopshub.deployment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param force deploy even though the environment is DOWN (maintainers/admins only)
 */
public record TriggerRequest(
        @NotNull Long environmentId,
        @NotBlank @Size(max = 100) @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9._+-]*$", message = "letters, digits, '.', '_', '+' and '-' only")
        String versionLabel,
        @Pattern(regexp = "^[0-9a-fA-F]{7,40}$", message = "must be a 7-40 character hex commit hash") String commitHash,
        @Size(max = 100) String branch,
        @Size(max = 500) String notes,
        Boolean force) {

    public boolean forced() {
        return Boolean.TRUE.equals(force);
    }
}
