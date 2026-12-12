package com.devopshub.notification.service;

import com.devopshub.notification.channel.WebhookSender;
import com.devopshub.notification.config.NotificationProperties;
import com.devopshub.notification.entity.Notification;
import com.devopshub.notification.entity.NotificationStatus;
import com.devopshub.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Delivers queued (webhook) notifications with exponential backoff: 30s, 60s, 120s... up to max attempts,
 * then FAILED. Not transactional as a whole so no DB connection is held during the HTTP call; if two instances
 * pick the same row, optimistic locking lets only one save its result.
 */
@Service
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);
    private static final int BATCH = 50;

    private final NotificationRepository repository;
    private final WebhookSender sender;
    private final NotificationProperties props;
    private final Clock clock;

    public NotificationDispatcher(NotificationRepository repository, WebhookSender sender,
                                  NotificationProperties props, Clock clock) {
        this.repository = repository;
        this.sender = sender;
        this.props = props;
        this.clock = clock;
    }

    /** Returns the number of notifications processed. */
    public int dispatchDue() {
        List<Notification> due = repository.findDue(NotificationStatus.QUEUED, Instant.now(clock), PageRequest.of(0, BATCH));
        for (Notification n : due) {
            try {
                sender.send(n);
                n.markSent(Instant.now(clock));
            } catch (Exception ex) {
                long backoff = 30L * (1L << Math.min(n.getAttempts(), 10));
                n.markAttemptFailed(ex.getMessage(), Instant.now(clock), props.maxAttempts(), backoff);
                log.warn("Notification {} attempt {} failed: {}", n.getId(), n.getAttempts(), ex.getMessage());
            }
            try {
                repository.save(n);
            } catch (OptimisticLockingFailureException ex) {
                log.debug("Notification {} was handled by another instance", n.getId());
            }
        }
        return due.size();
    }

    @Transactional
    public int purgeOld() {
        return repository.deleteOld(Instant.now(clock).minus(Duration.ofDays(props.retentionDays())));
    }
}
