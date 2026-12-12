package com.devopshub.catalog.dto;

import com.devopshub.catalog.entity.CatalogSystem;

import java.time.Instant;

public record SystemResponse(Long id, String name, String slug, String description, Long ownerTeamId,
                             long componentCount, Instant createdAt, Instant updatedAt, long version) {

    public static SystemResponse from(CatalogSystem s, long componentCount) {
        return new SystemResponse(s.getId(), s.getName(), s.getSlug(), s.getDescription(), s.getOwnerTeamId(),
                componentCount, s.getCreatedAt(), s.getUpdatedAt(), s.getVersion());
    }
}
