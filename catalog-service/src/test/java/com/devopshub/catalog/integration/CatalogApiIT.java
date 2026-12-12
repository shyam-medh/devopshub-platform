package com.devopshub.catalog.integration;

import com.devopshub.catalog.importer.CatalogInfoFetcher;
import com.devopshub.common.security.AuthenticatedUser;
import com.devopshub.common.security.JwtService;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@Import(CatalogApiIT.StubFetcher.class)
class CatalogApiIT extends AbstractPostgresIT {

    @TestConfiguration
    static class StubFetcher {
        @Bean
        @Primary
        CatalogInfoFetcher stubFetcher() {
            return uri -> {
                if (!uri.toString().equals("https://raw.githubusercontent.com/acme/orders/main/catalog-info.yaml")) {
                    throw new IllegalStateException("unexpected uri " + uri);
                }
                return "kind: Component\nmetadata:\n  name: Orders API\n  tags: [Orders]\nspec:\n  type: service\n"
                        + "  lifecycle: production\n  dependsOn: [platform-core, does-not-exist]\n";
            };
        }
    }

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;

    private String admin() {
        return jwt.generateAccessToken(new AuthenticatedUser(1L, "root", "ADMIN", List.of(), List.of()));
    }

    private String maintainerOf(long teamId) {
        return jwt.generateAccessToken(new AuthenticatedUser(10L + teamId, "maint" + teamId, "USER", List.of(teamId), List.of(teamId)));
    }

    private String plainUser() {
        return jwt.generateAccessToken(new AuthenticatedUser(99L, "plain", "USER", List.of(), List.of()));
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

    private String body(String name, String extra) {
        return "{\"name\":\"" + name + "\",\"kind\":\"SERVICE\",\"gitRepoUrl\":\"https://github.com/acme/" + name.replace(' ', '-') + "\""
                + (extra.isEmpty() ? "" : "," + extra) + "}";
    }

    private long idOf(ResultActions r) throws Exception {
        return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    @Order(1)
    void everythingRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/components")).andExpect(status().isUnauthorized());
    }

    @Test
    @Order(2)
    void adminCreatesComponentWithGeneratedSlugAndDuplicatesAreRejected() throws Exception {
        send(post("/api/components"), admin(), body("Platform Core", "\"tags\":[\"Core\",\"java\"],\"techStack\":[\"Spring Boot\"]"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("platform-core"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.lifecycle").value("EXPERIMENTAL"))
                .andExpect(jsonPath("$.tags[0]").value("core"))
                .andExpect(jsonPath("$.createdBy").value("root"));

        send(post("/api/components"), admin(), body("platform core", "")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COMPONENT_NAME_TAKEN"));
        send(post("/api/components"), admin(), "{\"name\":\"\",\"kind\":null,\"gitRepoUrl\":\"ftp://x\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(3));
    }

    @Test
    @Order(3)
    void ownershipRulesAreEnforced() throws Exception {
        send(post("/api/components"), plainUser(), body("Nope", "")).andExpect(status().isForbidden());
        send(post("/api/components"), maintainerOf(7), body("Billing", "\"ownerTeamId\":8")).andExpect(status().isForbidden());

        ResultActions created = send(post("/api/components"), maintainerOf(7), body("Billing", "\"ownerTeamId\":7"))
                .andExpect(status().isCreated());
        long id = idOf(created);

        send(put("/api/components/" + id), maintainerOf(8), body("Billing", "\"ownerTeamId\":7")).andExpect(status().isForbidden());
        send(put("/api/components/" + id), maintainerOf(7),
                body("Billing", "\"ownerTeamId\":7,\"description\":\"updated\",\"version\":0")).andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("updated"));
        // stale version
        send(put("/api/components/" + id), maintainerOf(7),
                body("Billing", "\"ownerTeamId\":7,\"version\":0")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"));
        // cannot give the component to a team you do not maintain
        send(put("/api/components/" + id), maintainerOf(7), body("Billing", "\"ownerTeamId\":9")).andExpect(status().isForbidden());
    }

    @Test
    @Order(4)
    void searchFiltersAndPaginates() throws Exception {
        send(get("/api/components?q=PLATFORM"), plainUser(), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].slug").value("platform-core"));
        send(get("/api/components?tag=core"), plainUser(), null).andExpect(jsonPath("$.totalElements").value(1));
        send(get("/api/components?ownerTeamId=7"), plainUser(), null).andExpect(jsonPath("$.content[0].name").value("Billing"));
        send(get("/api/components?size=1&page=1&sort=name"), plainUser(), null)
                .andExpect(jsonPath("$.content.length()").value(1)).andExpect(jsonPath("$.totalPages").value(2));
        send(get("/api/components?q=%25"), plainUser(), null).andExpect(jsonPath("$.totalElements").value(0));
        send(get("/api/components/slug/platform-core"), plainUser(), null).andExpect(status().isOk());
        send(get("/api/components/9999"), plainUser(), null).andExpect(status().isNotFound());
        send(get("/api/components?kind=BOGUS"), plainUser(), null).andExpect(status().isBadRequest());
    }

    @Test
    @Order(5)
    void dependencyGraphIsCycleCheckedAndImpactIsTransitive() throws Exception {
        long core = idOf(send(get("/api/components/slug/platform-core"), admin(), null));
        long billing = idOf(send(get("/api/components/slug/billing"), admin(), null));
        long web = idOf(send(post("/api/components"), admin(), body("Web App", "")));

        send(put("/api/components/" + billing + "/dependencies"), admin(), "{\"componentIds\":[" + core + "]}")
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].slug").value("platform-core"));
        send(put("/api/components/" + web + "/dependencies"), admin(), "{\"componentIds\":[" + billing + "]}")
                .andExpect(status().isOk());

        send(put("/api/components/" + core + "/dependencies"), admin(), "{\"componentIds\":[" + web + "]}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("DEPENDENCY_CYCLE"));
        send(put("/api/components/" + core + "/dependencies"), admin(), "{\"componentIds\":[" + core + "]}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("SELF_DEPENDENCY"));
        send(put("/api/components/" + core + "/dependencies"), admin(), "{\"componentIds\":[424242]}")
                .andExpect(status().isNotFound());

        send(get("/api/components/" + core + "/dependents"), plainUser(), null).andExpect(jsonPath("$.length()").value(1));
        send(get("/api/components/" + core + "/impact"), plainUser(), null)
                .andExpect(jsonPath("$.impacted.length()").value(2))
                .andExpect(jsonPath("$.impacted[0].depth").value(1))
                .andExpect(jsonPath("$.impacted[1].depth").value(2));
    }

    @Test
    @Order(6)
    void archivingHidesAndFreezesAComponent() throws Exception {
        long web = idOf(send(get("/api/components/slug/web-app"), admin(), null));

        send(delete("/api/components/" + web), plainUser(), null).andExpect(status().isForbidden());
        send(delete("/api/components/" + web), admin(), null).andExpect(status().isNoContent());

        send(get("/api/components?q=web"), plainUser(), null).andExpect(jsonPath("$.totalElements").value(0));
        send(get("/api/components?q=web&includeArchived=true"), plainUser(), null).andExpect(jsonPath("$.totalElements").value(1));
        send(put("/api/components/" + web), admin(), body("Web App", "")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("COMPONENT_ARCHIVED"));
        send(patch("/api/components/" + web + "/status"), admin(), "{\"status\":\"ACTIVE\"}").andExpect(status().isOk());
    }

    @Test
    @Order(7)
    void systemsGroupComponentsAndCannotBeDeletedWhileInUse() throws Exception {
        long system = idOf(send(post("/api/systems"), admin(), "{\"name\":\"Checkout\",\"description\":\"buy flow\"}")
                .andExpect(status().isCreated()));
        send(post("/api/components"), admin(), body("Cart", "\"systemId\":" + system))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.systemName").value("Checkout"));
        send(get("/api/systems/" + system), plainUser(), null).andExpect(jsonPath("$.componentCount").value(1));
        send(delete("/api/systems/" + system), admin(), null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SYSTEM_NOT_EMPTY"));
        send(post("/api/systems"), plainUser(), "{\"name\":\"Other\"}").andExpect(status().isForbidden());
    }

    @Test
    @Order(8)
    void importsFromCatalogInfoAndReportsUnresolvedDependencies() throws Exception {
        send(post("/api/components/import"), admin(), "{\"repoUrl\":\"https://evil.example/acme/orders\"}")
                .andExpect(status().isBadRequest());
        send(post("/api/components/import"), plainUser(), "{\"repoUrl\":\"https://github.com/acme/orders\"}")
                .andExpect(status().isForbidden());

        send(post("/api/components/import"), admin(), "{\"repoUrl\":\"https://github.com/acme/orders\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.component.name").value("Orders API"))
                .andExpect(jsonPath("$.component.lifecycle").value("PRODUCTION"))
                .andExpect(jsonPath("$.component.tags[0]").value("orders"))
                .andExpect(jsonPath("$.unresolvedDependencies[0]").value("does-not-exist"));

        long orders = idOf(send(get("/api/components/slug/orders-api"), admin(), null));
        send(get("/api/components/" + orders + "/dependencies"), admin(), null)
                .andExpect(jsonPath("$[0].slug").value("platform-core"));
    }
}
