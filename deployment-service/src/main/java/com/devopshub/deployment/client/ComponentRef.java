package com.devopshub.deployment.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ComponentRef(Long id, String name, String status, Long ownerTeamId) {

    public boolean isArchived() {
        return "ARCHIVED".equals(status);
    }
}
