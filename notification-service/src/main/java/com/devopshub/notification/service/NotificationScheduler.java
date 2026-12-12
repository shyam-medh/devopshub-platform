package com.devopshub.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "devopshub.notifications.dispatch-enabled", havingValue = "true", matchIfMissing = true)
public class NotificationScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationScheduler.class);

    private final NotificationDispatcher dispatcher;

    public NotificationScheduler(NotificationDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @Scheduled(fixedDelayString = "${devopshub.notifications.dispatch-interval-ms:5000}")
    public void dispatch() {
        int processed = dispatcher.dispatchDue();
        if (processed > 0) {
            log.debug("Dispatched {} queued notifications", processed);
        }
    }

    @Scheduled(cron = "0 15 3 * * *")
    public void purge() {
        log.info("Purged {} old notifications", dispatcher.purgeOld());
    }
}
