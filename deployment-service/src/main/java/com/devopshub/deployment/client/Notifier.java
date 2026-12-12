package com.devopshub.deployment.client;

/** Sends a user notification. Must never throw: a notification problem never affects a deployment. */
public interface Notifier {

    void notifyUser(Long userId, String username, String title, String message, String link);
}
