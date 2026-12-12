package com.devopshub.gateway;

import com.devopshub.common.security.AuthenticatedUser;
import com.devopshub.common.security.JwtService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "devopshub.gateway.rate-limit.auth-per-minute=4",
        "devopshub.gateway.rate-limit.default-per-minute=1000"})
@AutoConfigureMockMvc
class GatewayRoutingTest {

    private static final Map<String, HttpServer> STUBS = new java.util.LinkedHashMap<>();

    private static HttpServer stub(String name) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", ex -> {
                String auth = ex.getRequestHeaders().getFirst("Authorization");
                byte[] body = ("{\"service\":\"" + name + "\",\"path\":\"" + ex.getRequestURI().getPath() + "\",\"auth\":"
                        + (auth != null) + "}").getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "application/json");
                ex.sendResponseHeaders(200, body.length);
                ex.getResponseBody().write(body);
                ex.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void downstreams(DynamicPropertyRegistry registry) {
        Map.of("AUTH_SERVICE_URL", "auth", "CATALOG_SERVICE_URL", "catalog", "ENVIRONMENT_SERVICE_URL", "environment",
                "DEPLOYMENT_SERVICE_URL", "deployment", "NOTIFICATION_SERVICE_URL", "notification").forEach((prop, name) -> {
            HttpServer server = stub(name);
            STUBS.put(name, server);
            String url = "http://127.0.0.1:" + server.getAddress().getPort();
            registry.add(prop, () -> url);
        });
    }

    @AfterAll
    static void stop() {
        STUBS.values().forEach(s -> s.stop(0));
    }

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;

    private String token() {
        return "Bearer " + jwt.generateAccessToken(new AuthenticatedUser(1L, "u", "USER", List.of(), List.of()));
    }

    @Test
    void rejectsRequestsWithoutAValidToken() throws Exception {
        mvc.perform(get("/api/components")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(get("/api/components").header("Authorization", "Bearer nope")).andExpect(status().isUnauthorized());
    }

    @Test
    void routesToTheRightServiceMostSpecificFirst() throws Exception {
        String t = token();
        mvc.perform(get("/api/components").header("Authorization", t)).andExpect(jsonPath("$.service").value("catalog"));
        mvc.perform(get("/api/components/5").header("Authorization", t)).andExpect(jsonPath("$.service").value("catalog"));
        mvc.perform(get("/api/systems").header("Authorization", t)).andExpect(jsonPath("$.service").value("catalog"));
        mvc.perform(get("/api/components/5/environments").header("Authorization", t)).andExpect(jsonPath("$.service").value("environment"));
        mvc.perform(get("/api/environments/9/health-history").header("Authorization", t)).andExpect(jsonPath("$.service").value("environment"));
        mvc.perform(get("/api/components/5/deployments/current").header("Authorization", t)).andExpect(jsonPath("$.service").value("deployment"));
        mvc.perform(get("/api/deployments/3").header("Authorization", t)).andExpect(jsonPath("$.service").value("deployment"));
        mvc.perform(get("/api/teams").header("Authorization", t)).andExpect(jsonPath("$.service").value("auth"));
        mvc.perform(get("/api/notifications/unread-count").header("Authorization", t))
                .andExpect(jsonPath("$.service").value("notification")).andExpect(jsonPath("$.path").value("/api/notifications/unread-count"))
                .andExpect(jsonPath("$.auth").value(true));
    }

    @Test
    void internalApisAreNeverExposed() throws Exception {
        mvc.perform(post("/api/internal/notifications").header("Authorization", token()).contentType("application/json").content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void corsPreflightAllowsOnlyConfiguredOrigins() throws Exception {
        mvc.perform(options("/api/components").header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/api/components").header("Origin", "http://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void platformStatusIsPublicAndReportsEachService() throws Exception {
        // the stubs answer 200 for /actuator/health too
        mvc.perform(get("/api/gateway/status")).andExpect(status().isOk())
                .andExpect(jsonPath("$.services.auth.status").value("UP"))
                .andExpect(jsonPath("$.services.length()").value(5));
    }

    @Test
    void loginIsRateLimitedPerClient() throws Exception {
        for (int i = 0; i < 4; i++) {
            mvc.perform(post("/api/auth/login").contentType("application/json").content("{}")).andExpect(status().isOk());
        }
        mvc.perform(post("/api/auth/login").contentType("application/json").content("{}"))
                .andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));
    }
}
