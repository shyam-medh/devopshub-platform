package com.devopshub.gateway.controller;

import com.devopshub.gateway.service.ProxyRoutingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Collections;

/**
 * Controller: Gateway Dynamic Reverse Proxy.
 * Routes all incoming REST traffic targeting /api/{service}/** to the appropriate downstream microservice.
 */
@RestController
@Tag(name = "Gateway Reverse Proxy", description = "Routes requests to auth, project, environment, deployment, and notification services")
public class GatewayProxyController {

    private final ProxyRoutingService proxyRoutingService;

    /**
     * Caption: Constructor Injection
     * Injects the ProxyRoutingService dependency.
     */
    public GatewayProxyController(ProxyRoutingService proxyRoutingService) {
        this.proxyRoutingService = proxyRoutingService;
    }

    /**
     * Caption: Catch-All Ingress Route Handler
     * Intercepts all HTTP methods (GET, POST, PUT, PATCH, DELETE) matching /api/{service}/**
     * and streams them through the ProxyRoutingService.
     *
     * @param service The microservice destination prefix (auth, projects, environments, deployments, notifications)
     * @param request The servlet request containing path, query parameters, headers, and payload
     * @return ResponseEntity Forwarded response from the downstream service
     */
    @RequestMapping("/api/{service}/**")
    @Operation(summary = "Proxy API Request", description = "Forwards client request to the target downstream microservice")
    public ResponseEntity<byte[]> proxyRequest(
            @PathVariable("service") String service,
            HttpServletRequest request) throws IOException {

        String fullUri = request.getRequestURI();
        if (request.getQueryString() != null && !request.getQueryString().isBlank()) {
            fullUri += "?" + request.getQueryString();
        }

        HttpHeaders headers = extractHeaders(request);
        byte[] body = request.getInputStream().readAllBytes();
        HttpMethod method = HttpMethod.valueOf(request.getMethod().toUpperCase());

        return proxyRoutingService.forwardRequest(service, fullUri, method, headers, body);
    }

    /**
     * Caption: Extract Incoming Request Headers
     * Copies all client headers into a Spring HttpHeaders collection.
     *
     * @param request The servlet request
     * @return HttpHeaders populated with all incoming headers
     */
    private HttpHeaders extractHeaders(HttpServletRequest request) {
        HttpHeaders headers = new HttpHeaders();
        Collections.list(request.getHeaderNames()).forEach(headerName ->
            headers.addAll(headerName, Collections.list(request.getHeaders(headerName)))
        );
        return headers;
    }
}

