package com.devopshub.catalog.dto;

import com.devopshub.catalog.entity.ComponentKind;
import com.devopshub.catalog.entity.Lifecycle;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * Create/replace payload for a component. {@code slug} is optional on create (derived from the name) and
 * ignored on update. {@code version} is optional on update: when sent it must match the stored version.
 */
public record ComponentRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 100) @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$", message = "must be lowercase letters, digits and single dashes")
        String slug,
        @Size(max = 500) String description,
        @NotNull ComponentKind kind,
        Lifecycle lifecycle,
        @NotBlank @Size(max = 255) @Pattern(regexp = "^https?://\\S+$", message = "must be an http(s) URL") String gitRepoUrl,
        @Size(max = 100) String defaultBranch,
        @Size(max = 20) Set<@Size(min = 1, max = 50) String> techStack,
        @Size(max = 20) Set<@Size(min = 1, max = 30) @Pattern(regexp = "^[A-Za-z0-9-]+$", message = "letters, digits and dashes only") String> tags,
        Long ownerTeamId,
        Long systemId,
        Long version) {
}
