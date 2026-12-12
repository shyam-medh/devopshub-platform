package com.devopshub.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "devopshub.auth")
public record AuthProperties(long refreshTokenDays, int maxFailedLogins, long lockMinutes) {

    public AuthProperties {
        refreshTokenDays = refreshTokenDays > 0 ? refreshTokenDays : 7;
        maxFailedLogins = maxFailedLogins > 0 ? maxFailedLogins : 5;
        lockMinutes = lockMinutes > 0 ? lockMinutes : 15;
    }
}
