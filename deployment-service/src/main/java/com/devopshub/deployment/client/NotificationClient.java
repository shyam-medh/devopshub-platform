package com.devopshub.deployment.client;

import com.devopshub.deployment.client.dto.NotificationSendDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * REST Client: Synchronously dispatches alerts to notification-service over HTTP.
 * Implements graceful degradation so that notification transport issues do not abort deployment workflows.
 */
@Component
public class NotificationClient {

    private static final Logger log = LoggerFactory.getLogger(NotificationClient.class);
    private final RestClient restClient;

    /**
     * Caption: Constructor Injection with Configured Base URL
     * Configures the RestClient with the remote notification-service base URL.
     *
     * @param notificationServiceUrl Configured service URL (default: http://localhost:8085)
     */
    public NotificationClient(@Value("${services.notification-service.url:http://localhost:8085}") String notificationServiceUrl) {
        this.restClient = RestClient.builder()
            .baseUrl(notificationServiceUrl)
            .build();
    }

    /**
     * Caption: Constructor for Unit Testing
     * Allows supplying a pre-configured or mocked RestClient.
     *
     * @param restClient Custom RestClient instance
     */
    public NotificationClient(RestClient restClient) {
        this.restClient = restClient;
    }

    /**
     * Caption: Dispatch Notification Alert
     * Posts a notification payload to /api/notifications.
     * Fails gracefully with a log warning if notification-service is temporarily unavailable.
     *
     * @param request Alert payload including recipient, title, message, and channel
     */
    public void sendNotification(NotificationSendDto request) {
        try {
            restClient.post()
                .uri("/api/notifications")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toBodilessEntity();
            log.info("Dispatched deployment alert to notification-service for recipient={}", request.recipient());
        } catch (Exception ex) {
            log.warn("Failed to dispatch alert to notification-service: {}. Proceeding without blocking deployment.", ex.getMessage());
        }
    }
}

