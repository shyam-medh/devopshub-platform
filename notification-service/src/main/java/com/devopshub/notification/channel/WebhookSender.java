package com.devopshub.notification.channel;

import com.devopshub.notification.entity.Notification;

/** Delivers a QUEUED notification to an external system. Throws on failure so the dispatcher can retry. */
public interface WebhookSender {

    void send(Notification notification) throws Exception;
}
