package com.devopshub.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "devopshub.admin")
public record AdminProperties(String username, String password, String email) {
}
