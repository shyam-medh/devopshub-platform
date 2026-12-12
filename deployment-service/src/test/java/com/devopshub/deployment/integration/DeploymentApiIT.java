package com.devopshub.deployment.integration;

import com.devopshub.common.security.AuthenticatedUser;
import com.devopshub.common.security.JwtService;
import com.devopshub.deployment.client.ComponentRef;
import com.devopshub.deployment.client.EnvironmentRef;
import com.devopshub.deployment.client.Notifier;
import com.devopshub.deployment.client.PeerServices;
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

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = "devopshub.pipeline.step-delay-ms=150")
@Import(DeploymentApiIT.Stubs.class)
class DeploymentApiIT extends AbstractPostgresIT {

    record Sent(Long userId, String title) {
    }

    static final List<Sent> SENT = new CopyOnWriteArrayList<>();

    /**
     * component 1: owner team 7. component 2: archived.
     * env 10 DEV healthy, 11 PRODUCTION healthy, 12 STAGING DOWN (all of component 1); env 13 belongs to component 99.
     */
    @TestConfiguration
    static class Stubs {
        @Bean
        @Primary
        PeerServices peers() {
            Map<Long, ComponentRef> components = Map.of(
                    1L, new ComponentRef(1L, "payments", "ACTIVE", 7L),
                    2L, new ComponentRef(2L, "legacy", "ARCHIVED", 7L));
            Map<Long, EnvironmentRef> envs = Map.of(
                    10L, new EnvironmentRef(10L, 1L, "DEV", "HEALTHY"),
                    11L, new EnvironmentRef(11L, 1L, "PRODUCTION", "HEALTHY"),
                    12L, new EnvironmentRef(12L, 1L, "STAGING", "DOWN"),
                    13L, new EnvironmentRef(13L, 99L, "DEV", "HEALTHY"));
            return new PeerServices() {
                public Optional<ComponentRef> findComponent(Long id) { return Optional.ofNullable(components.get(id)); }
                public Optional<EnvironmentRef> findEnvironment(Long id) { return Optional.ofNullable(envs.get(id)); }
            };
        }

        @Bean
        @Primary
        Notifier notifier() {
            return (userId, username, title, message, link) -> SENT.add(new Sent(userId, title));
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;

    private String admin() {
        return jwt.generateAccessToken(new AuthenticatedUser(1L, "root", "ADMIN", List.of(), List.of()));
    }

    private String member() {
        return jwt.generateAccessToken(new AuthenticatedUser(21L, "dev", "USER", List.of(7L), List.of()));
    }

    private String maintainer() {
        return jwt.generateAccessToken(new AuthenticatedUser(22L, "lead", "USER", List.of(7L), List.of(7L)));
    }

    private String outsider() {
        return jwt.generateAccessToken(new AuthenticatedUser(99L, "outsider", "USER", List.of(), List.of()));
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

    private String trigger(long env, String version, String extra) {
        return "{\"environmentId\":" + env + ",\"versionLabel\":\"" + version + "\"" + (extra.isEmpty() ? "" : "," + extra) + "}";
    }

    private long idOf(ResultActions r) throws Exception {
        return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private String statusOf(long id) throws Exception {
        return JsonPath.read(mvc.perform(get("/api/deployments/" + id).header("Authorization", "Bearer " + admin()))
                .andReturn().getResponse().getContentAsString(), "$.status");
    }

    private void awaitStatus(long id, String expected) {
        await().atMost(Duration.ofSeconds(15)).pollInterval(Duration.ofMillis(100)).untilAsserted(() -> assertThat(statusOf(id)).isEqualTo(expected));
    }

    private static long v1;
    private static long v2;

    @Test
    @Order(1)
    void triggerRulesAreEnforced() throws Exception {
        mvc.perform(post("/api/components/1/deployments")).andExpect(status().isUnauthorized());

        send(post("/api/components/1/deployments"), outsider(), trigger(10, "1.0.0", "")).andExpect(status().isForbidden());
        send(post("/api/components/1/deployments"), member(), trigger(11, "1.0.0", "")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only an ADMIN or a maintainer of the owning team can deploy to PRODUCTION"));
        send(post("/api/components/404/deployments"), admin(), trigger(10, "1.0.0", "")).andExpect(status().isNotFound());
        send(post("/api/components/1/deployments"), admin(), trigger(999, "1.0.0", "")).andExpect(status().isNotFound());
        send(post("/api/components/1/deployments"), admin(), trigger(13, "1.0.0", "")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ENVIRONMENT_MISMATCH"));
        send(post("/api/components/2/deployments"), admin(), trigger(10, "1.0.0", "")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("COMPONENT_ARCHIVED"));
        send(post("/api/components/1/deployments"), admin(), "{\"environmentId\":10,\"versionLabel\":\"bad label!\",\"commitHash\":\"zz\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.length()").value(2));

        // DOWN environment: blocked, force only for maintainers
        send(post("/api/components/1/deployments"), maintainer(), trigger(12, "1.0.0", "")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ENVIRONMENT_DOWN"));
        send(post("/api/components/1/deployments"), member(), trigger(12, "1.0.0", "\"force\":true")).andExpect(status().isForbidden());
    }

    @Test
    @Order(2)
    void deploymentRunsThroughThePipelineAndNotifiesTheTriggerer() throws Exception {
        ResultActions created = send(post("/api/components/1/deployments"), member(),
                trigger(10, "1.0.0", "\"commitHash\":\"ABCDEF1\",\"branch\":\"release\",\"notes\":\"first\""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.triggeredByUsername").value("dev"))
                .andExpect(jsonPath("$.commitHash").value("abcdef1"))
                .andExpect(jsonPath("$.environmentType").value("DEV"));
        v1 = idOf(created);

        // environment is busy while the run is active
        send(post("/api/components/1/deployments"), member(), trigger(10, "1.0.1", "")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DEPLOYMENT_IN_PROGRESS"));

        awaitStatus(v1, "SUCCEEDED");

        send(get("/api/deployments/" + v1 + "/events"), outsider(), null)
                .andExpect(jsonPath("$[0].toStatus").value("PENDING"))
                .andExpect(jsonPath("$[1].toStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[2].message").value("Building artifact"))
                .andExpect(jsonPath("$[-1:].toStatus").value("SUCCEEDED"));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(SENT).anyMatch(s -> s.userId().equals(21L) && s.title().equals("Deployment #" + v1 + " SUCCEEDED")));
        // intermediate states (IN_PROGRESS) must not produce "finished" notifications
        assertThat(SENT).noneMatch(s -> s.title().equals("Deployment #" + v1 + " IN_PROGRESS"));
    }

    @Test
    @Order(3)
    void rollbackRestoresThePreviousVersion() throws Exception {
        ResultActions second = send(post("/api/components/1/deployments"), member(), trigger(10, "2.0.0", "")).andExpect(status().isCreated());
        v2 = idOf(second);
        awaitStatus(v2, "SUCCEEDED");

        send(get("/api/components/1/deployments/current"), outsider(), null)
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].versionLabel").value("2.0.0"));

        send(post("/api/deployments/" + v1 + "/rollback"), maintainer(), null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NOT_CURRENT"));
        send(post("/api/deployments/" + v2 + "/rollback"), member(), null).andExpect(status().isForbidden());

        ResultActions rolled = send(post("/api/deployments/" + v2 + "/rollback"), maintainer(), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.versionLabel").value("1.0.0"))
                .andExpect(jsonPath("$.rollbackOfDeploymentId").value(v2));
        long rollbackId = idOf(rolled);
        assertThat(statusOf(v2)).isEqualTo("ROLLED_BACK");
        awaitStatus(rollbackId, "SUCCEEDED");

        send(get("/api/components/1/deployments/current"), outsider(), null).andExpect(jsonPath("$[0].versionLabel").value("1.0.0"));
        send(post("/api/deployments/" + rollbackId + "/rollback"), maintainer(), null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NO_PREVIOUS_VERSION"));
    }

    @Test
    @Order(4)
    void cancelStopsThePipelineAndFailureIsReported() throws Exception {
        long cancelled = idOf(send(post("/api/components/1/deployments"), member(), trigger(10, "3.0.0", "")));
        send(post("/api/deployments/" + cancelled + "/cancel"), outsider(), null).andExpect(status().isForbidden());
        send(post("/api/deployments/" + cancelled + "/cancel"), member(), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        send(post("/api/deployments/" + cancelled + "/cancel"), member(), null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        await().during(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(3)).untilAsserted(() ->
                assertThat(statusOf(cancelled)).isEqualTo("CANCELLED"));

        long failing = idOf(send(post("/api/components/1/deployments"), member(), trigger(10, "4.0.0-fail", "")));
        awaitStatus(failing, "FAILED");
        send(get("/api/components/1/deployments?status=FAILED"), outsider(), null).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @Order(5)
    void onlyAdminsMayForceTransitionsAndTheMachineStillApplies() throws Exception {
        long id = idOf(send(post("/api/components/1/deployments"), maintainer(), trigger(11, "5.0.0", "")).andExpect(status().isCreated()));
        send(post("/api/deployments/" + id + "/transition"), maintainer(), "{\"to\":\"FAILED\"}").andExpect(status().isForbidden());
        send(post("/api/deployments/" + id + "/transition"), admin(), "{\"to\":\"SUCCEEDED\"}").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        awaitStatus(id, "SUCCEEDED");
    }
}
