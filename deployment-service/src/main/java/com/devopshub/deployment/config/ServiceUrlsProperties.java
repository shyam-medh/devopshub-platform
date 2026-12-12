package com.devopshub.deployment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "devopshub.services")
public record ServiceUrlsProperties(String catalogUrl, String environmentUrl, String notificationUrl, String internalApiKey) {
}
