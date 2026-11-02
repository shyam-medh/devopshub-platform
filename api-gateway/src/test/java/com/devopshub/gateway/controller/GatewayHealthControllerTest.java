package com.devopshub.gateway.controller;

import com.devopshub.gateway.service.ProxyRoutingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Unit Test: GatewayHealthController status and route directory endpoints.
 */
@ExtendWith(MockitoExtension.class)
class GatewayHealthControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ProxyRoutingService proxyRoutingService;

    @BeforeEach
    void setUp() {
        GatewayHealthController controller = new GatewayHealthController(proxyRoutingService);
        this.mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("Should return gateway status UP and route map on GET /")
    void shouldReturnGatewayStatus_OnRootEndpoint() throws Exception {
        // GIVEN
        when(proxyRoutingService.getServiceRouteMap()).thenReturn(Map.of(
            "projects", "http://localhost:8081",
            "auth", "http://localhost:8082"
        ));

        // WHEN & THEN
        mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.service").value("api-gateway"))
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.gatewayPort").value(8080))
            .andExpect(jsonPath("$.routes.projects").value("http://localhost:8081"))
            .andExpect(jsonPath("$.routes.auth").value("http://localhost:8082"));
    }

    @Test
    @DisplayName("Should return gateway status on GET /api/gateway/status")
    void shouldReturnGatewayStatus_OnStatusEndpoint() throws Exception {
        // GIVEN
        when(proxyRoutingService.getServiceRouteMap()).thenReturn(Map.of(
            "environments", "http://localhost:8083"
        ));

        // WHEN & THEN
        mockMvc.perform(get("/api/gateway/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.routes.environments").value("http://localhost:8083"));
    }
}

