package com.devopshub.notification.integration;

import com.devopshub.common.security.AuthenticatedUser;
import com.devopshub.common.security.JwtService;
import com.devopshub.notification.channel.WebhookSender;
import com.devopshub.notification.entity.Notification;
import com.devopshub.notification.service.NotificationDispatcher;
import com.devopshub.test.AbstractPostgresIT;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = "devopshub.notifications.dispatch-enabled=false")
@Import(NotificationApiIT.Stubs.class)
class NotificationApiIT extends AbstractPostgresIT {

    static final AtomicBoolean WEBHOOK_UP = new AtomicBoolean(false);
    static final List<String> DELIVERED = new ArrayList<>();

    @TestConfiguration
    static class Stubs {
        @Bean
        @Primary
        WebhookSender sender() {
            return (Notification n) -> {
                if (!WEBHOOK_UP.get()) {
                    throw new IllegalStateException("hook down");
                }
                DELIVERED.add(n.getTitle());
            };
        }
    }

    private static final String KEY = "local-dev-internal-key";

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @Autowired NotificationDispatcher dispatcher;

    private String user(long id) {
        return jwt.generateAccessToken(new AuthenticatedUser(id, "user" + id, "USER", List.of(), List.of()));
    }

    private ResultActions send(MockHttpServletRequestBuilder b, String token, String body) throws Exception {
        if (body != null) {
            b.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(b);
    }

    private ResultActions internal(String key, String body) throws Exception {
        MockHttpServletRequestBuilder b = post("/api/internal/notifications").contentType(MediaType.APPLICATION_JSON).content(body);
        if (key != null) {
            b.header("X-Internal-Api-Key", key);
        }
        return mvc.perform(b);
    }

    private static String note(long user, String title, String extra) {
        return "{\"recipientUserId\":" + user + ",\"title\":\"" + title + "\",\"message\":\"body\"" + (extra.isEmpty() ? "" : "," + extra) + "}";
    }

    @Test
    @Order(1)
    void internalEndpointRequiresTheApiKeyAndUserEndpointsRequireAToken() throws Exception {
        internal(null, note(1, "x", "")).andExpect(status().isUnauthorized());
        internal("wrong", note(1, "x", "")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        // a user token does not open the internal endpoint
        send(post("/api/internal/notifications"), user(1), note(1, "x", "")).andExpect(status().isUnauthorized());
        internal(KEY, "{\"title\":\"\"}").andExpect(status().isBadRequest());
    }

    @Test
    @Order(2)
    void inboxIsPrivateAndTracksReadState() throws Exception {
        internal(KEY, note(1, "first", "\"type\":\"DEPLOYMENT\"")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SENT")).andExpect(jsonPath("$.channel").value("IN_APP"));
        internal(KEY, note(1, "second", "")).andExpect(status().isCreated());
        long otherId = ((Number) JsonPath.read(internal(KEY, note(2, "for user two", "")).andReturn().getResponse().getContentAsString(), "$.id")).longValue();

        send(get("/api/notifications/unread-count"), user(1), null).andExpect(jsonPath("$.unread").value(2));
        send(get("/api/notifications"), user(1), null).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].title").value("second"));

        // user 1 cannot touch user 2's notification
        send(patch("/api/notifications/" + otherId + "/read"), user(1), null).andExpect(status().isNotFound());
        send(delete("/api/notifications/" + otherId), user(1), null).andExpect(status().isNotFound());

        long firstId = ((Number) JsonPath.read(send(get("/api/notifications?sort=createdAt,asc&size=1"), user(1), null)
                .andReturn().getResponse().getContentAsString(), "$.content[0].id")).longValue();
        send(patch("/api/notifications/" + firstId + "/read"), user(1), null).andExpect(jsonPath("$.read").value(true));
        send(get("/api/notifications?unread=true"), user(1), null).andExpect(jsonPath("$.totalElements").value(1));

        send(post("/api/notifications/read-all"), user(1), null).andExpect(jsonPath("$.updated").value(1));
        send(get("/api/notifications/unread-count"), user(1), null).andExpect(jsonPath("$.unread").value(0));
        send(get("/api/notifications/unread-count"), user(2), null).andExpect(jsonPath("$.unread").value(1));

        send(delete("/api/notifications/" + firstId), user(1), null).andExpect(status().isNoContent());
    }

    @Test
    @Order(3)
    void webhookNotificationsAreQueuedAndRetriedUntilDelivered() throws Exception {
        internal(KEY, note(3, "alert", "\"channel\":\"WEBHOOK\"")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("QUEUED"));
        // webhook notifications never show up in the in-app inbox
        send(get("/api/notifications"), user(3), null).andExpect(jsonPath("$.totalElements").value(0));

        WEBHOOK_UP.set(false);
        assertThat(dispatcher.dispatchDue()).isEqualTo(1);   // fails, backs off 30s
        assertThat(dispatcher.dispatchDue()).isZero();         // not due yet
        assertThat(DELIVERED).isEmpty();
    }
}
