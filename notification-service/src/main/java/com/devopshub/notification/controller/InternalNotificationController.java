package com.devopshub.notification.controller;

import com.devopshub.common.error.DevOpsHubException;
import com.devopshub.notification.config.NotificationProperties;
import com.devopshub.notification.dto.NotificationResponse;
import com.devopshub.notification.dto.SendRequest;
import com.devopshub.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Service-to-service entry point, protected by a shared secret instead of a user token.
 * Keep it unreachable from outside: the API gateway does not route {@code /api/internal/**}.
 */
@RestController
@RequestMapping("/api/internal/notifications")
@Hidden
public class InternalNotificationController {

    private final NotificationService service;
    private final NotificationProperties props;

    public InternalNotificationController(NotificationService service, NotificationProperties props) {
        this.service = service;
        this.props = props;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public NotificationResponse send(@RequestHeader(value = "X-Internal-Api-Key", required = false) String apiKey,
                                     @Valid @RequestBody SendRequest request) {
        requireKey(apiKey);
        return service.accept(request);
    }

    private void requireKey(String provided) {
        String expected = props.internalApiKey();
        boolean valid = expected != null && !expected.isBlank() && provided != null
                && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8));
        if (!valid) {
            throw DevOpsHubException.unauthorized("Missing or invalid internal API key");
        }
    }
}
