package com.devopshub.auth.integration;

import com.devopshub.test.AbstractPostgresIT;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end API flow against a real PostgreSQL (Flyway migrations + validate). */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AuthApiIT extends AbstractPostgresIT {

    @Autowired MockMvc mvc;

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder b,
                               String token, String body) throws Exception {
        b.contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(b);
    }

    private String read(ResultActions r, String path) throws Exception {
        return String.valueOf((Object) JsonPath.read(r.andReturn().getResponse().getContentAsString(), path));
    }

    private String login(String user, String pass) throws Exception {
        ResultActions r = json(post("/api/auth/login"), null,
                "{\"username\":\"" + user + "\",\"password\":\"" + pass + "\"}").andExpect(status().isOk());
        return read(r, "$.accessToken");
    }

    @Test
    @Order(1)
    void registerCannotEscalateToAdminAndThenLoginWorks() throws Exception {
        json(post("/api/auth/register"), null,
                "{\"username\":\"alice\",\"email\":\"alice@x.io\",\"password\":\"Password1\",\"role\":\"ADMIN\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"));

        String token = login("alice", "Password1");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("alice"));
    }

    @Test
    @Order(2)
    void validationAndDuplicatesUseTheStandardErrorBody() throws Exception {
        json(post("/api/auth/register"), null, "{\"username\":\"a\",\"email\":\"bad\",\"password\":\"x\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors").isNotEmpty());

        json(post("/api/auth/register"), null,
                "{\"username\":\"alice\",\"email\":\"other@x.io\",\"password\":\"Password1\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
    }

    @Test
    @Order(3)
    void protectedEndpointsRequireAuthAndAdminRole() throws Exception {
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users").header("Authorization", "Bearer garbage")).andExpect(status().isUnauthorized());

        String userToken = login("alice", "Password1");
        mvc.perform(get("/api/users").header("Authorization", "Bearer " + userToken)).andExpect(status().isForbidden());

        String adminToken = login("admin", "Admin12345");
        mvc.perform(get("/api/users").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @Order(4)
    void refreshTokenRotationAndReuseDetection() throws Exception {
        ResultActions first = json(post("/api/auth/login"), null, "{\"username\":\"alice\",\"password\":\"Password1\"}");
        String refresh1 = read(first, "$.refreshToken");

        ResultActions second = json(post("/api/auth/refresh"), null, "{\"refreshToken\":\"" + refresh1 + "\"}")
                .andExpect(status().isOk());
        String refresh2 = read(second, "$.refreshToken");
        assertThat(refresh2).isNotEqualTo(refresh1);

        // old token re-use -> rejected and the whole family revoked
        json(post("/api/auth/refresh"), null, "{\"refreshToken\":\"" + refresh1 + "\"}").andExpect(status().isUnauthorized());
        json(post("/api/auth/refresh"), null, "{\"refreshToken\":\"" + refresh2 + "\"}").andExpect(status().isUnauthorized());
    }

    @Test
    @Order(5)
    void teamLifecycleWithMaintainerPermissions() throws Exception {
        String adminToken = login("admin", "Admin12345");
        String aliceToken = login("alice", "Password1");

        json(post("/api/teams"), aliceToken, "{\"name\":\"Platform\"}").andExpect(status().isForbidden());

        ResultActions created = json(post("/api/teams"), adminToken, "{\"name\":\"Platform\",\"description\":\"core\"}")
                .andExpect(status().isCreated());
        String teamId = read(created, "$.id");
        json(post("/api/teams"), adminToken, "{\"name\":\"platform\"}").andExpect(status().isConflict());

        // alice is not a maintainer yet
        String aliceId = read(mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + aliceToken)), "$.user.id");
        json(post("/api/teams/" + teamId + "/members"), aliceToken, "{\"userId\":" + aliceId + "}")
                .andExpect(status().isForbidden());

        json(post("/api/teams/" + teamId + "/members"), adminToken,
                "{\"userId\":" + aliceId + ",\"role\":\"MAINTAINER\"}").andExpect(status().isCreated());

        // new token carries team claims
        String fresh = login("alice", "Password1");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + fresh))
                .andExpect(jsonPath("$.teams[0].role").value("MAINTAINER"));

        // the only maintainer cannot be removed / demoted
        mvc.perform(delete("/api/teams/" + teamId + "/members/" + aliceId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("LAST_MAINTAINER"));
    }

    @Test
    @Order(6)
    void lastAdminCannotBeDemotedOrDisabled() throws Exception {
        String adminToken = login("admin", "Admin12345");
        String adminId = read(mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + adminToken)), "$.user.id");

        json(patch("/api/users/" + adminId + "/role"), adminToken, "{\"role\":\"USER\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("LAST_ADMIN"));
        json(patch("/api/users/" + adminId + "/enabled"), adminToken, "{\"enabled\":false}")
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @Order(7)
    void accountLocksAfterFiveBadPasswords() throws Exception {
        json(post("/api/auth/register"), null,
                "{\"username\":\"bob\",\"email\":\"bob@x.io\",\"password\":\"Password1\"}").andExpect(status().isCreated());
        for (int i = 0; i < 5; i++) {
            json(post("/api/auth/login"), null, "{\"username\":\"bob\",\"password\":\"wrong-pass1\"}")
                    .andExpect(status().isUnauthorized());
        }
        json(post("/api/auth/login"), null, "{\"username\":\"bob\",\"password\":\"Password1\"}")
                .andExpect(status().is(423));
    }
}
