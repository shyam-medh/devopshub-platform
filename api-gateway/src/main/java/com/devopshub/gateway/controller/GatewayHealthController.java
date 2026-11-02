package com.devopshub.gateway.controller;

import com.devopshub.gateway.service.ProxyRoutingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Controller: Gateway Diagnostics and Health Routing Directory.
 * Exposes ingress status, gateway version, and registered backend microservice destinations.
 */
@RestController
@Tag(name = "Gateway Status", description = "Diagnostics and active microservice routing table")
public class GatewayHealthController {

    private final ProxyRoutingService proxyRoutingService;

    /**
     * Caption: Constructor Injection
     * Injects the ProxyRoutingService to inspect active service routes.
     */
    public GatewayHealthController(ProxyRoutingService proxyRoutingService) {
        this.proxyRoutingService = proxyRoutingService;
    }

    /**
     * Caption: Gateway Root Status Endpoint
     * Returns the operational status of the API Gateway and the directory of upstream routes.
     *
     * @return Map containing gateway metadata and route mappings
     */
    @GetMapping({"/", "/api/gateway/status"})
    @Operation(summary = "Gateway Root Status", description = "Inspect gateway health, timestamp, and registered microservice routes")
    public ResponseEntity<Map<String, Object>> getGatewayStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("service", "api-gateway");
        status.put("status", "UP");
        status.put("gatewayPort", 8080);
        status.put("timestamp", Instant.now().toString());
        status.put("routes", proxyRoutingService.getServiceRouteMap());
        return ResponseEntity.ok(status);
    }
}

