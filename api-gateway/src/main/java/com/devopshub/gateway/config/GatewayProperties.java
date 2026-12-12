package com.devopshub.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Map;

@ConfigurationProperties(prefix = "devopshub.gateway")
public record GatewayProperties(List<String> corsAllowedOrigins, RateLimit rateLimit, Map<String, String> downstream) {

    public GatewayProperties {
        corsAllowedOrigins = corsAllowedOrigins == null ? List.of() : corsAllowedOrigins;
        rateLimit = rateLimit == null ? new RateLimit(true, 30, 600) : rateLimit;
        downstream = downstream == null ? Map.of() : downstream;
    }

    public record RateLimit(boolean enabled, int authPerMinute, int defaultPerMinute) {
        public RateLimit {
            authPerMinute = authPerMinute > 0 ? authPerMinute : 30;
            defaultPerMinute = defaultPerMinute > 0 ? defaultPerMinute : 600;
        }
    }
}
