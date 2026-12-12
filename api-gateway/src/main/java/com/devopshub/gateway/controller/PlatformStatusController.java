package com.devopshub.gateway.controller;

import com.devopshub.gateway.config.GatewayProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

/** Public, cheap health overview of the whole platform (probes every service's /actuator/health in parallel). */
@RestController
@Tag(name = "Platform")
public class PlatformStatusController {

    private final Map<String, String> downstream;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();

    public PlatformStatusController(GatewayProperties props) {
        this.downstream = new TreeMap<>(props.downstream());
    }

    @GetMapping("/api/gateway/status")
    @Operation(summary = "Health of every platform service")
    public Map<String, Object> status() {
        Map<String, CompletableFuture<Map<String, Object>>> probes = new LinkedHashMap<>();
        downstream.forEach((name, url) -> probes.put(name, CompletableFuture.supplyAsync(() -> probe(url))));

        Map<String, Object> services = new LinkedHashMap<>();
        boolean allUp = true;
        for (var entry : probes.entrySet()) {
            Map<String, Object> result = entry.getValue().join();
            services.put(entry.getKey(), result);
            allUp &= "UP".equals(result.get("status"));
        }
        return Map.of("status", allUp ? "UP" : "DEGRADED", "services", services);
    }

    private Map<String, Object> probe(String baseUrl) {
        long started = System.nanoTime();
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/actuator/health"))
                    .timeout(Duration.ofSeconds(2)).GET().build();
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            boolean up = response.statusCode() == 200;
            return Map.of("status", up ? "UP" : "DOWN", "responseMs", (System.nanoTime() - started) / 1_000_000);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Map.of("status", "DOWN", "responseMs", (System.nanoTime() - started) / 1_000_000);
        } catch (Exception ex) {
            return Map.of("status", "DOWN", "responseMs", (System.nanoTime() - started) / 1_000_000);
        }
    }

    /** Names of configured services, for tests/diagnostics. */
    List<String> serviceNames() {
        return List.copyOf(downstream.keySet());
    }
}
