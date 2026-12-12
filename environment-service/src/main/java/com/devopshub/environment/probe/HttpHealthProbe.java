package com.devopshub.environment.probe;

import com.devopshub.common.error.DevOpsHubException;
import com.devopshub.environment.config.HealthProperties;
import com.devopshub.environment.entity.EnvironmentStatus;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * GETs the health URL: 2xx = HEALTHY (DEGRADED when slower than the threshold), anything else / failure = DOWN.
 */
@Component
public class HttpHealthProbe implements HealthProbe {

    private final HealthProperties props;
    private final HttpClient client;

    public HttpHealthProbe(HealthProperties props) {
        this.props = props;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(props.timeoutMs()))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public ProbeResult probe(String serverUrl, String healthCheckPath) {
        long started = System.nanoTime();
        try {
            URI target = UrlGuard.validate(stripTrailingSlash(serverUrl) + healthCheckPath);
            HttpRequest request = HttpRequest.newBuilder(target)
                    .timeout(Duration.ofMillis(props.timeoutMs())).GET().build();
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            long ms = elapsedMs(started);
            int code = response.statusCode();
            if (code >= 200 && code < 300) {
                EnvironmentStatus status = ms > props.degradedAfterMs() ? EnvironmentStatus.DEGRADED : EnvironmentStatus.HEALTHY;
                return new ProbeResult(status, ms, code, status == EnvironmentStatus.DEGRADED ? "Slow response" : "OK");
            }
            return new ProbeResult(EnvironmentStatus.DOWN, ms, code, "Unexpected HTTP status " + code);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new ProbeResult(EnvironmentStatus.DOWN, elapsedMs(started), null, "Probe interrupted");
        } catch (DevOpsHubException ex) {
            return new ProbeResult(EnvironmentStatus.DOWN, elapsedMs(started), null, ex.getMessage());
        } catch (Exception ex) {
            return new ProbeResult(EnvironmentStatus.DOWN, elapsedMs(started), null,
                    "Unreachable: " + ex.getClass().getSimpleName());
        }
    }

    private static long elapsedMs(long startedNanos) {
        return (System.nanoTime() - startedNanos) / 1_000_000;
    }

    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
