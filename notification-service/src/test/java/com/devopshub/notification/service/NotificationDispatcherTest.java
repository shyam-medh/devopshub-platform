package com.devopshub.notification.service;

import com.devopshub.notification.channel.WebhookSender;
import com.devopshub.notification.config.NotificationProperties;
import com.devopshub.notification.entity.Notification;
import com.devopshub.notification.entity.NotificationChannel;
import com.devopshub.notification.entity.NotificationStatus;
import com.devopshub.notification.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationDispatcherTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock NotificationRepository repository;
    @Mock WebhookSender sender;

    private NotificationDispatcher dispatcher() {
        var props = new NotificationProperties("k", "http://hook", true, 5000, 3, 90);
        return new NotificationDispatcher(repository, sender, props, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private Notification queued() {
        Notification n = new Notification(1L, "u", "t", "m", "T", NotificationChannel.WEBHOOK, null);
        n.scheduleAttempt(NOW.minusSeconds(1));
        return n;
    }

    @Test
    void successfulDeliveryMarksSent() {
        Notification n = queued();
        when(repository.findDue(any(), any(), any())).thenReturn(List.of(n));

        assertThat(dispatcher().dispatchDue()).isEqualTo(1);

        assertThat(n.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(n.getSentAt()).isEqualTo(NOW);
    }

    @Test
    void failureBacksOffThenGivesUpAfterMaxAttempts() throws Exception {
        Notification n = queued();
        when(repository.findDue(any(), any(), any())).thenReturn(List.of(n));
        doThrow(new IllegalStateException("boom")).when(sender).send(n);
        NotificationDispatcher d = dispatcher();

        d.dispatchDue();
        assertThat(n.getStatus()).isEqualTo(NotificationStatus.QUEUED);
        assertThat(n.getAttempts()).isEqualTo(1);
        assertThat(n.getNextAttemptAt()).isEqualTo(NOW.plusSeconds(30));
        assertThat(n.getLastError()).isEqualTo("boom");

        d.dispatchDue();
        assertThat(n.getNextAttemptAt()).isEqualTo(NOW.plusSeconds(60));

        d.dispatchDue();
        assertThat(n.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(n.getNextAttemptAt()).isNull();
    }
}
