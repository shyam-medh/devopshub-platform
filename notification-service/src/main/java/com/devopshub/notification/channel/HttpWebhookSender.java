package com.devopshub.notification.channel;

import com.devopshub.notification.config.NotificationProperties;
import com.devopshub.notification.entity.Notification;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** Posts a Slack-compatible {@code {"text": "..."}} payload to the operator-configured webhook URL. */
@Component
public class HttpWebhookSender implements WebhookSender {

    private final NotificationProperties props;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER).build();

    public HttpWebhookSender(NotificationProperties props) {
        this.props = props;
    }

    @Override
    public void send(Notification n) throws Exception {
        if (!props.webhookConfigured()) {
            throw new IllegalStateException("No webhook URL configured (NOTIFICATION_WEBHOOK_URL)");
        }
        String text = "*" + n.getTitle() + "*\n" + n.getMessage() + (n.getLink() != null ? "\n" + n.getLink() : "");
        String json = "{\"text\":\"" + escape(text) + "\"}";
        HttpRequest request = HttpRequest.newBuilder(URI.create(props.webhookUrl()))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8)).build();
        HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException("Webhook responded with HTTP " + response.statusCode());
        }
    }

    private static String escape(String value) {
        StringBuilder sb = new StringBuilder();
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
