package com.devopshub.notification.dto;

import com.devopshub.notification.entity.Notification;
import com.devopshub.notification.entity.NotificationChannel;
import com.devopshub.notification.entity.NotificationStatus;

import java.time.Instant;

public record NotificationResponse(Long id, String title, String message, String type, String link,
                                   NotificationChannel channel, NotificationStatus status,
                                   boolean read, Instant readAt, Instant createdAt) {

    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getTitle(), n.getMessage(), n.getType(), n.getLink(),
                n.getChannel(), n.getStatus(), n.getReadAt() != null, n.getReadAt(), n.getCreatedAt());
    }
}
