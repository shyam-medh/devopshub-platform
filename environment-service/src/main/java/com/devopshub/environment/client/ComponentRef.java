package com.devopshub.environment.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** The subset of catalog-service's component response this service needs. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ComponentRef(Long id, String name, String status, Long ownerTeamId) {

    public boolean isArchived() {
        return "ARCHIVED".equals(status);
    }
}
