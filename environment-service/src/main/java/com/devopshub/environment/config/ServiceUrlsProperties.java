package com.devopshub.environment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "devopshub.services")
public record ServiceUrlsProperties(String catalogUrl) {
}
