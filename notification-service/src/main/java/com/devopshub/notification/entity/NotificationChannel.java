package com.devopshub.notification.entity;

public enum NotificationChannel {
    /** Shown in the user's inbox; delivered the moment it is stored. */
    IN_APP,
    /** Posted to the configured chat webhook (Slack-compatible), with retries. */
    WEBHOOK
}
