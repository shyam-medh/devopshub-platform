package com.devopshub.notification.entity;

import com.devopshub.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "notifications")
public class Notification extends BaseEntity {

    @Column(name = "recipient_user_id", nullable = false)
    private Long recipientUserId;

    @Column(name = "recipient_name", length = 50)
    private String recipientName;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(nullable = false, length = 30)
    private String type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationStatus status = NotificationStatus.QUEUED;

    @Column(length = 300)
    private String link;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "last_error", length = 300)
    private String lastError;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "read_at")
    private Instant readAt;

    protected Notification() {
    }

    public Notification(Long recipientUserId, String recipientName, String title, String message, String type,
                        NotificationChannel channel, String link) {
        this.recipientUserId = recipientUserId;
        this.recipientName = recipientName;
        this.title = title;
        this.message = message;
        this.type = type;
        this.channel = channel;
        this.link = link;
    }

    public void markSent(Instant at) {
        this.status = NotificationStatus.SENT;
        this.sentAt = at;
        this.nextAttemptAt = null;
        this.lastError = null;
    }

    public void markAttemptFailed(String error, Instant now, int maxAttempts, long backoffSeconds) {
        this.attempts++;
        this.lastError = error != null && error.length() > 300 ? error.substring(0, 300) : error;
        if (attempts >= maxAttempts) {
            this.status = NotificationStatus.FAILED;
            this.nextAttemptAt = null;
        } else {
            this.nextAttemptAt = now.plusSeconds(backoffSeconds);
        }
    }

    /** Queues the notification for its first (or next) delivery attempt at the given time. */
    public void scheduleAttempt(Instant at) {
        this.status = NotificationStatus.QUEUED;
        this.nextAttemptAt = at;
    }

    public void markRead(Instant at) {
        if (readAt == null) {
            readAt = at;
        }
    }

    public Long getRecipientUserId() { return recipientUserId; }
    public String getRecipientName() { return recipientName; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public String getType() { return type; }
    public NotificationChannel getChannel() { return channel; }
    public NotificationStatus getStatus() { return status; }
    public String getLink() { return link; }
    public int getAttempts() { return attempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public String getLastError() { return lastError; }
    public Instant getSentAt() { return sentAt; }
    public Instant getReadAt() { return readAt; }
}
