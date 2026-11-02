package com.devopshub.gateway.controller;

import com.devopshub.gateway.service.ProxyRoutingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Unit Test: GatewayProxyController reverse proxy routing and error status handling.
 */
@ExtendWith(MockitoExtension.class)
class GatewayProxyControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ProxyRoutingService proxyRoutingService;

    @BeforeEach
    void setUp() {
        GatewayProxyController controller = new GatewayProxyController(proxyRoutingService);
        this.mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("Should forward GET /api/projects/1 to downstream project-service")
    void shouldProxyGetProjectRequest() throws Exception {
        // GIVEN
        String responseJson = "{\"id\": 1, \"name\": \"Payment Service\"}";
        HttpHeaders respHeaders = new HttpHeaders();
        respHeaders.setContentType(MediaType.APPLICATION_JSON);

        when(proxyRoutingService.forwardRequest(
            eq("projects"),
            eq("/api/projects/1"),
            eq(HttpMethod.GET),
            any(HttpHeaders.class),
            any(byte[].class)
        )).thenReturn(new ResponseEntity<>(responseJson.getBytes(StandardCharsets.UTF_8), respHeaders, 200));

        // WHEN & THEN
        mockMvc.perform(get("/api/projects/1"))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.name").value("Payment Service"));

        verify(proxyRoutingService).forwardRequest(
            eq("projects"), eq("/api/projects/1"), eq(HttpMethod.GET), any(HttpHeaders.class), any(byte[].class)
        );
    }

    @Test
    @DisplayName("Should forward POST /api/auth/login with request body")
    void shouldProxyPostLoginRequest() throws Exception {
        // GIVEN
        String requestJson = "{\"username\": \"shyam\", \"password\": \"secret\"}";
        String responseJson = "{\"token\": \"jwt-token-sample\", \"username\": \"shyam\"}";
        HttpHeaders respHeaders = new HttpHeaders();
        respHeaders.setContentType(MediaType.APPLICATION_JSON);

        when(proxyRoutingService.forwardRequest(
            eq("auth"),
            eq("/api/auth/login"),
            eq(HttpMethod.POST),
            any(HttpHeaders.class),
            any(byte[].class)
        )).thenReturn(new ResponseEntity<>(responseJson.getBytes(StandardCharsets.UTF_8), respHeaders, 200));

        // WHEN & THEN
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").value("jwt-token-sample"))
            .andExpect(jsonPath("$.username").value("shyam"));

        verify(proxyRoutingService).forwardRequest(
            eq("auth"), eq("/api/auth/login"), eq(HttpMethod.POST), any(HttpHeaders.class), any(byte[].class)
        );
    }

    @Test
    @DisplayName("Should return 503 when downstream service is offline")
    void shouldReturn503_WhenDownstreamServiceIsOffline() throws Exception {
        // GIVEN
        String errorJson = "{\"status\": 503, \"error\": \"Service Unavailable\", \"message\": \"Downstream service 'deployments' is temporarily unreachable\"}";
        HttpHeaders respHeaders = new HttpHeaders();
        respHeaders.setContentType(MediaType.APPLICATION_JSON);

        when(proxyRoutingService.forwardRequest(
            eq("deployments"),
            eq("/api/deployments"),
            eq(HttpMethod.GET),
            any(HttpHeaders.class),
            any(byte[].class)
        )).thenReturn(new ResponseEntity<>(errorJson.getBytes(StandardCharsets.UTF_8), respHeaders, 503));

        // WHEN & THEN
        mockMvc.perform(get("/api/deployments"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.status").value(503))
            .andExpect(jsonPath("$.error").value("Service Unavailable"));
    }
}

