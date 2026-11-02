package com.devopshub.gateway.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Service Layer: Reverse Proxy Routing Engine.
 * Resolves downstream microservice endpoints, scrubs hop-by-hop headers, propagates correlation IDs,
 * and handles fail-safes when downstream microservices are offline.
 */
@Service
public class ProxyRoutingService {

    private static final Logger log = LoggerFactory.getLogger(ProxyRoutingService.class);

    private static final Set<String> HOP_BY_HOP_HEADERS = Set.of(
        "connection",
        "keep-alive",
        "proxy-authenticate",
        "proxy-authorization",
        "te",
        "trailers",
        "transfer-encoding",
        "upgrade",
        "host",
        "content-length"
    );

    private final Map<String, String> serviceRouteMap;
    private final RestClient restClient;

    /**
     * Caption: Constructor Injection with Configured Service URLs
     * Initializes the downstream routing directory from application properties.
     */
    public ProxyRoutingService(
            @Value("${services.auth-service.url:http://localhost:8082}") String authUrl,
            @Value("${services.project-service.url:http://localhost:8081}") String projectUrl,
            @Value("${services.environment-service.url:http://localhost:8083}") String environmentUrl,
            @Value("${services.deployment-service.url:http://localhost:8084}") String deploymentUrl,
            @Value("${services.notification-service.url:http://localhost:8085}") String notificationUrl) {

        this.serviceRouteMap = Map.of(
            "auth", authUrl,
            "projects", projectUrl,
            "environments", environmentUrl,
            "deployments", deploymentUrl,
            "notifications", notificationUrl
        );

        this.restClient = RestClient.builder().build();
    }

    /**
     * Caption: Package-private Constructor for Unit Testing
     * Allows injecting a custom RestClient and Route Map in test harnesses.
     */
    ProxyRoutingService(Map<String, String> serviceRouteMap, RestClient restClient) {
        this.serviceRouteMap = serviceRouteMap;
        this.restClient = restClient;
    }

    /**
     * Caption: Get Service Route Map
     * Returns an unmodifiable snapshot of the registered downstream microservice targets.
     *
     * @return Map of route prefix to service base URL
     */
    public Map<String, String> getServiceRouteMap() {
        return this.serviceRouteMap;
    }

    /**
     * Caption: Forward HTTP Request to Target Microservice
     * Proxies the incoming request to the matching downstream service, preserving headers, payload, and status.
     *
     * @param serviceName Service prefix identifier (e.g. auth, projects, environments, deployments, notifications)
     * @param requestUri Full path and query string requested by the client (e.g. /api/projects?status=ACTIVE)
     * @param method HTTP method verb (GET, POST, PUT, DELETE, PATCH)
     * @param headers Incoming HTTP headers
     * @param body Optional request body payload
     * @return ResponseEntity containing downstream response status, headers, and body
     */
    public ResponseEntity<byte[]> forwardRequest(
            String serviceName,
            String requestUri,
            HttpMethod method,
            HttpHeaders headers,
            byte[] body) {

        String baseUrl = serviceRouteMap.get(serviceName.toLowerCase(Locale.ROOT));
        if (baseUrl == null) {
            String notFoundJson = String.format(
                "{\"status\": 404, \"error\": \"Not Found\", \"message\": \"No microservice registered for prefix: '%s'\"}",
                serviceName
            );
            HttpHeaders errHeaders = new HttpHeaders();
            errHeaders.setContentType(MediaType.APPLICATION_JSON);
            return new ResponseEntity<>(notFoundJson.getBytes(StandardCharsets.UTF_8), errHeaders, HttpStatus.NOT_FOUND);
        }

        String targetUrl = baseUrl + requestUri;
        log.debug("Proxying {} {} -> {}", method, requestUri, targetUrl);

        try {
            var requestSpec = restClient.method(method).uri(targetUrl);

            // Propagate incoming headers (excluding hop-by-hop headers)
            headers.forEach((headerName, headerValues) -> {
                if (!isHopByHopHeader(headerName)) {
                    requestSpec.header(headerName, headerValues.toArray(new String[0]));
                }
            });

            // Ensure correlation ID is propagated downstream
            String requestId = MDC.get("requestId");
            if (requestId != null && headers.getFirst("X-DevOpsHub-Request-Id") == null) {
                requestSpec.header("X-DevOpsHub-Request-Id", requestId);
            }

            // Attach request body if provided
            if (body != null && body.length > 0) {
                requestSpec.body(body);
            }

            return requestSpec.exchange((clientRequest, clientResponse) -> {
                HttpHeaders responseHeaders = new HttpHeaders();
                clientResponse.getHeaders().forEach((headerName, headerValues) -> {
                    if (!isHopByHopHeader(headerName)) {
                        responseHeaders.addAll(headerName, headerValues);
                    }
                });

                InputStream responseStream = clientResponse.getBody();
                byte[] responseBytes = responseStream != null ? responseStream.readAllBytes() : new byte[0];

                return new ResponseEntity<>(responseBytes, responseHeaders, clientResponse.getStatusCode());
            });

        } catch (ResourceAccessException ex) {
            log.error("Downstream service '{}' at '{}' is unreachable: {}", serviceName, targetUrl, ex.getMessage());
            String errorJson = String.format(
                "{\"status\": 503, \"error\": \"Service Unavailable\", \"message\": \"Downstream service '%s' is temporarily unreachable\", \"target\": \"%s\"}",
                serviceName, targetUrl
            );
            HttpHeaders errHeaders = new HttpHeaders();
            errHeaders.setContentType(MediaType.APPLICATION_JSON);
            return new ResponseEntity<>(errorJson.getBytes(StandardCharsets.UTF_8), errHeaders, HttpStatus.SERVICE_UNAVAILABLE);

        } catch (Exception ex) {
            log.error("Internal gateway error while proxying to '{}': {}", serviceName, ex.getMessage(), ex);
            String errorJson = String.format(
                "{\"status\": 502, \"error\": \"Bad Gateway\", \"message\": \"Failed to route request to '%s': %s\"}",
                serviceName, ex.getMessage()
            );
            HttpHeaders errHeaders = new HttpHeaders();
            errHeaders.setContentType(MediaType.APPLICATION_JSON);
            return new ResponseEntity<>(errorJson.getBytes(StandardCharsets.UTF_8), errHeaders, HttpStatus.BAD_GATEWAY);
        }
    }

    /**
     * Caption: Check if Header is Hop-by-Hop
     * Identifies connection-specific headers that must not be forwarded by a proxy according to RFC 2616.
     *
     * @param headerName Header name to test
     * @return true if header is hop-by-hop, false otherwise
     */
    private boolean isHopByHopHeader(String headerName) {
        return headerName != null && HOP_BY_HOP_HEADERS.contains(headerName.toLowerCase(Locale.ROOT));
    }
}
