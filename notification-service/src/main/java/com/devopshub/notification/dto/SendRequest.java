package com.devopshub.notification.dto;

import com.devopshub.notification.entity.NotificationChannel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Internal delivery request from other DevOpsHub services. {@code channel} defaults to IN_APP. */
public record SendRequest(
        @NotNull Long recipientUserId,
        @Size(max = 50) String recipientName,
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 1000) String message,
        @Size(max = 30) String type,
        @Size(max = 300) String link,
        NotificationChannel channel) {
}
