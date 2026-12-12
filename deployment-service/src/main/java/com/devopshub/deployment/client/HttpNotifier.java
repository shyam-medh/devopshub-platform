package com.devopshub.deployment.client;

import com.devopshub.common.client.ServiceClients;
import com.devopshub.deployment.config.ServiceUrlsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Posts to notification-service's internal endpoint (shared API key, no user token: it runs on a pipeline thread).
 * Failures are logged and swallowed.
 */
@Component
public class HttpNotifier implements Notifier {

    private static final Logger log = LoggerFactory.getLogger(HttpNotifier.class);

    private final RestClient client;
    private final String apiKey;

    public HttpNotifier(ServiceUrlsProperties urls) {
        this.client = ServiceClients.create(urls.notificationUrl());
        this.apiKey = urls.internalApiKey();
    }

    @Override
    public void notifyUser(Long userId, String username, String title, String message, String link) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("recipientUserId", userId);
        body.put("recipientName", username);
        body.put("title", title);
        body.put("message", message);
        body.put("type", "DEPLOYMENT");
        body.put("link", link);
        body.put("channel", "IN_APP");
        try {
            client.post().uri("/api/internal/notifications")
                    .header("X-Internal-Api-Key", apiKey)
                    .body(body).retrieve().toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Could not deliver notification '{}' to user {}: {}", title, userId, ex.getMessage());
        }
    }
}
