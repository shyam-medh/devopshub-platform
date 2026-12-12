package com.devopshub.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Imports a component from {@code catalog-info.yaml} in a GitHub repository. */
public record ImportRequest(
        @NotBlank @Pattern(regexp = "^https://github\\.com/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/?$",
                message = "must look like https://github.com/<owner>/<repo>") String repoUrl,
        String branch,
        Long ownerTeamId,
        Long systemId) {
}
