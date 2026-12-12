package com.devopshub.environment.integration;

import com.devopshub.common.security.AuthenticatedUser;
import com.devopshub.common.security.JwtService;
import com.devopshub.environment.client.CatalogClient;
import com.devopshub.environment.client.ComponentRef;
import com.devopshub.test.AbstractPostgresIT;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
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

import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = "devopshub.health.enabled=false")
@Import(EnvironmentApiIT.StubCatalog.class)
class EnvironmentApiIT extends AbstractPostgresIT {

    /** component 1 owned by team 7, component 2 archived, anything else unknown. */
    @TestConfiguration
    static class StubCatalog {
        @Bean
        @Primary
        CatalogClient catalogClient() {
            Map<Long, ComponentRef> known = Map.of(
                    1L, new ComponentRef(1L, "payments", "ACTIVE", 7L),
                    2L, new ComponentRef(2L, "legacy", "ARCHIVED", 7L));
            return id -> Optional.ofNullable(known.get(id));
        }
    }

    private static HttpServer target;
    private static final AtomicInteger TARGET_STATUS = new AtomicInteger(200);
    private static String targetUrl;

    @BeforeAll
    static void startTarget() throws Exception {
        target = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        target.createContext("/health", ex -> {
            ex.sendResponseHeaders(TARGET_STATUS.get(), -1);
            ex.close();
        });
        target.start();
        targetUrl = "http://127.0.0.1:" + target.getAddress().getPort();
    }

    @AfterAll
    static void stopTarget() {
        target.stop(0);
    }

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;

    private String admin() {
        return jwt.generateAccessToken(new AuthenticatedUser(1L, "root", "ADMIN", List.of(), List.of()));
    }

    private String maintainer(long team) {
        return jwt.generateAccessToken(new AuthenticatedUser(50L + team, "m" + team, "USER", List.of(team), List.of(team)));
    }

    private String viewer() {
        return jwt.generateAccessToken(new AuthenticatedUser(99L, "viewer", "USER", List.of(), List.of()));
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

    private long idOf(ResultActions r) throws Exception {
        return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private static long envId;

    @Test
    @Order(1)
    void maintainerOfOwningTeamCreatesEnvironment() throws Exception {
        mvc.perform(get("/api/components/1/environments")).andExpect(status().isUnauthorized());

        String body = "{\"type\":\"DEV\",\"serverUrl\":\"" + targetUrl + "\",\"healthCheckPath\":\"/health\"}";
        envId = idOf(send(post("/api/components/1/environments"), maintainer(7), body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("UNKNOWN"))
                .andExpect(jsonPath("$.healthCheckPath").value("/health")));
    }

    @Test
    @Order(2)
    void creationRulesAreEnforced() throws Exception {
        String ok = "{\"type\":\"STAGING\",\"serverUrl\":\"" + targetUrl + "\"}";
        send(post("/api/components/1/environments"), viewer(), ok).andExpect(status().isForbidden());
        send(post("/api/components/1/environments"), maintainer(8), ok).andExpect(status().isForbidden());
        send(post("/api/components/404/environments"), admin(), ok).andExpect(status().isNotFound());
        send(post("/api/components/2/environments"), admin(), ok).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("COMPONENT_ARCHIVED"));
        send(post("/api/components/1/environments"), admin(), "{\"type\":\"DEV\",\"serverUrl\":\"" + targetUrl + "\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ENVIRONMENT_EXISTS"));
        send(post("/api/components/1/environments"), admin(), "{\"type\":\"STAGING\",\"serverUrl\":\"http://169.254.169.254\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("URL_NOT_ALLOWED"));
        send(post("/api/components/1/environments"), admin(), "{\"type\":\"QA\",\"serverUrl\":\"ftp://x\"}")
                .andExpect(status().isBadRequest());

        // default health path applied
        send(post("/api/components/1/environments"), admin(), ok).andExpect(status().isCreated())
                .andExpect(jsonPath("$.healthCheckPath").value("/actuator/health"));
        send(get("/api/components/1/environments"), viewer(), null).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("DEV"));
    }

    @Test
    @Order(3)
    void onDemandCheckTracksStatusTransitionsAndHistory() throws Exception {
        TARGET_STATUS.set(200);
        send(post("/api/environments/" + envId + "/check"), viewer(), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("HEALTHY"))
                .andExpect(jsonPath("$.lastStatusChangeAt").isNotEmpty());

        TARGET_STATUS.set(503);
        send(post("/api/environments/" + envId + "/check"), viewer(), null)
                .andExpect(jsonPath("$.status").value("DOWN"));

        send(get("/api/environments?status=DOWN"), viewer(), null)
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].id").value(envId));

        send(get("/api/environments/" + envId + "/health-history"), viewer(), null)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].status").value("DOWN"))
                .andExpect(jsonPath("$[0].httpStatus").value(503))
                .andExpect(jsonPath("$[1].status").value("HEALTHY"))
                .andExpect(jsonPath("$[1].source").value("ON_DEMAND"));
    }

    @Test
    @Order(4)
    void manualOverrideUpdateAndDelete() throws Exception {
        send(patch("/api/environments/" + envId + "/status"), viewer(), "{\"status\":\"HEALTHY\"}").andExpect(status().isForbidden());
        send(patch("/api/environments/" + envId + "/status"), maintainer(7), "{\"status\":\"DEGRADED\",\"reason\":\"planned work\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DEGRADED"));
        send(get("/api/environments/" + envId + "/health-history?limit=1"), viewer(), null)
                .andExpect(jsonPath("$[0].source").value("MANUAL"))
                .andExpect(jsonPath("$[0].message").value("Manual override: planned work"));

        send(put("/api/environments/" + envId), maintainer(7), "{\"serverUrl\":\"" + targetUrl + "\",\"healthCheckPath\":\"/other\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.healthCheckPath").value("/other"));
        send(put("/api/environments/" + envId), maintainer(8), "{\"serverUrl\":\"" + targetUrl + "\"}").andExpect(status().isForbidden());

        send(delete("/api/environments/" + envId), maintainer(7), null).andExpect(status().isNoContent());
        send(get("/api/environments/" + envId), viewer(), null).andExpect(status().isNotFound());
    }
}
