package com.devopshub.gateway.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Filter: Distributed Correlation ID Filter.
 * Guarantees every incoming request has an X-DevOpsHub-Request-Id header for distributed tracing.
 * Populates SLF4J MDC so all logs emit the correlation ID.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String CORRELATION_ID_HEADER = "X-DevOpsHub-Request-Id";
    public static final String MDC_KEY = "requestId";

    /**
     * Caption: Intercept and Tag Request
     * Extracts existing correlation ID or creates a fresh UUID, attaching it to MDC and response headers.
     *
     * @param request The incoming HTTP request
     * @param response The outgoing HTTP response
     * @param filterChain The servlet filter execution chain
     */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String correlationId = request.getHeader(CORRELATION_ID_HEADER);
        if (correlationId == null || correlationId.trim().isEmpty()) {
            correlationId = UUID.randomUUID().toString();
        }

        // Attach correlation ID to outgoing response headers for client diagnostics
        response.setHeader(CORRELATION_ID_HEADER, correlationId);

        // Populate SLF4J Mapped Diagnostic Context for structured logging
        MDC.put(MDC_KEY, correlationId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }
}

