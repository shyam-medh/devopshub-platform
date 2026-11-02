package com.devopshub.deployment.client.dto;

/**
 * Data Transfer Object: Outbound alert payload sent to notification-service.
 *
 * @param recipient Target email address, Slack channel, or user ID
 * @param title Short headline summarizing the deployment status change
 * @param message Detailed log or status message of the deployment run
 * @param channel Delivery channel identifier (EMAIL, SLACK, IN_APP, WEBHOOK)
 */
public record NotificationSendDto(
    String recipient,
    String title,
    String message,
    String channel
) {}

