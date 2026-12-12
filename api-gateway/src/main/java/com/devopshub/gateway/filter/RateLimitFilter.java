package com.devopshub.gateway.filter;

import com.devopshub.gateway.config.GatewayProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed-window, per-client-IP limiter. Credential endpoints get a much smaller budget than everything else
 * (brute-force protection). In-memory: with several gateway instances put the limiter in front (or use Redis).
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000;

    private record Window(long start, int count) {
    }

    private final GatewayProperties.RateLimit limits;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitFilter(GatewayProperties.RateLimit limits) {
        this.limits = limits;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "OPTIONS".equals(request.getMethod()) || path.startsWith("/actuator") || path.equals("/api/gateway/status");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean credentialPath = request.getRequestURI().startsWith("/api/auth/");
        int limit = credentialPath ? limits.authPerMinute() : limits.defaultPerMinute();
        String key = (credentialPath ? "auth:" : "api:") + request.getRemoteAddr();
        long now = System.currentTimeMillis();

        if (windows.size() > 10_000) {
            windows.entrySet().removeIf(e -> now - e.getValue().start() >= WINDOW_MS);
        }
        Window window = windows.merge(key, new Window(now, 1),
                (old, fresh) -> now - old.start() >= WINDOW_MS ? fresh : new Window(old.start(), old.count() + 1));

        if (window.count() > limit) {
            long retryAfter = Math.max(1, (WINDOW_MS - (now - window.start()) + 999) / 1000);
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retryAfter));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"status\":429,\"error\":\"Too Many Requests\",\"code\":\"RATE_LIMITED\","
                    + "\"message\":\"Rate limit exceeded. Retry in " + retryAfter + " seconds.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
