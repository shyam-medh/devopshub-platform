package com.devopshub.catalog.dto;

import com.devopshub.catalog.entity.Component;
import com.devopshub.catalog.entity.ComponentKind;
import com.devopshub.catalog.entity.ComponentStatus;
import com.devopshub.catalog.entity.Lifecycle;

import java.time.Instant;
import java.util.List;

public record ComponentResponse(
        Long id, String name, String slug, String description,
        ComponentKind kind, Lifecycle lifecycle, ComponentStatus status,
        String gitRepoUrl, String defaultBranch,
        List<String> techStack, List<String> tags,
        Long ownerTeamId, Long systemId, String systemName,
        String createdBy, Instant createdAt, Instant updatedAt, long version) {

    public static ComponentResponse from(Component c) {
        return new ComponentResponse(
                c.getId(), c.getName(), c.getSlug(), c.getDescription(),
                c.getKind(), c.getLifecycle(), c.getStatus(),
                c.getGitRepoUrl(), c.getDefaultBranch(),
                c.getTechStack().stream().sorted().toList(), c.getTags().stream().sorted().toList(),
                c.getOwnerTeamId(),
                c.getSystem() != null ? c.getSystem().getId() : null,
                c.getSystem() != null ? c.getSystem().getName() : null,
                c.getCreatedBy(), c.getCreatedAt(), c.getUpdatedAt(), c.getVersion());
    }
}
