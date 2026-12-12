package com.devopshub.notification.service;

import com.devopshub.common.error.DevOpsHubException;
import com.devopshub.common.security.CurrentUser;
import com.devopshub.notification.dto.NotificationResponse;
import com.devopshub.notification.dto.SendRequest;
import com.devopshub.notification.entity.Notification;
import com.devopshub.notification.entity.NotificationChannel;
import com.devopshub.notification.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@Transactional
public class NotificationService {

    private final NotificationRepository repository;
    private final Clock clock;

    public NotificationService(NotificationRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Stores a notification. IN_APP is delivered immediately; WEBHOOK is queued for the dispatcher. */
    public NotificationResponse accept(SendRequest request) {
        NotificationChannel channel = request.channel() != null ? request.channel() : NotificationChannel.IN_APP;
        Notification n = new Notification(request.recipientUserId(), request.recipientName(), request.title().trim(),
                request.message().trim(), request.type() == null || request.type().isBlank() ? "GENERAL" : request.type(),
                channel, request.link());
        Instant now = Instant.now(clock);
        if (channel == NotificationChannel.IN_APP) {
            n.markSent(now);
        } else {
            n.scheduleAttempt(now);
        }
        return NotificationResponse.from(repository.save(n));
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> inbox(boolean unreadOnly, Pageable pageable) {
        return repository.inbox(CurrentUser.require().id(), unreadOnly, pageable).map(NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return repository.unreadCount(CurrentUser.require().id());
    }

    public NotificationResponse markRead(Long id) {
        Notification n = own(id);
        n.markRead(Instant.now(clock));
        return NotificationResponse.from(repository.save(n));
    }

    public int markAllRead() {
        return repository.markAllRead(CurrentUser.require().id(), Instant.now(clock));
    }

    public void delete(Long id) {
        repository.delete(own(id));
    }

    private Notification own(Long id) {
        // 404 (not 403) for someone else's notification so ids cannot be probed
        return repository.findByIdAndRecipientUserId(id, CurrentUser.require().id())
                .orElseThrow(() -> DevOpsHubException.notFound("Notification not found with id " + id));
    }
}
