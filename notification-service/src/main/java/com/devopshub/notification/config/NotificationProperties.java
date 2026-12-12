package com.devopshub.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "devopshub.notifications")
public record NotificationProperties(String internalApiKey, String webhookUrl, boolean dispatchEnabled,
                                     long dispatchIntervalMs, int maxAttempts, int retentionDays) {

    public NotificationProperties {
        dispatchIntervalMs = dispatchIntervalMs > 0 ? dispatchIntervalMs : 5000;
        maxAttempts = maxAttempts > 0 ? maxAttempts : 4;
        retentionDays = retentionDays > 0 ? retentionDays : 90;
    }

    public boolean webhookConfigured() {
        return webhookUrl != null && !webhookUrl.isBlank();
    }
}
