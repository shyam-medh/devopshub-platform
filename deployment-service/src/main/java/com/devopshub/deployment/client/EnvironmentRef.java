package com.devopshub.deployment.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EnvironmentRef(Long id, Long componentId, String type, String status) {

    public boolean isDown() {
        return "DOWN".equals(status);
    }

    public boolean isProduction() {
        return "PRODUCTION".equals(type);
    }
}
