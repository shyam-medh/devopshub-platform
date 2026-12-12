package com.devopshub.common.client;

import com.devopshub.common.security.CurrentUser;
import com.devopshub.common.web.RequestIdFilter;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * Builds {@link RestClient}s for service-to-service calls: bounded timeouts, the caller's bearer token
 * and the correlation id are forwarded automatically.
 */
public final class ServiceClients {

    private ServiceClients() {
    }

    public static RestClient create(String baseUrl, Duration connectTimeout, Duration readTimeout) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(readTimeout);
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .requestInterceptor((request, body, execution) -> {
                    CurrentUser.bearerToken().ifPresent(t -> request.getHeaders().set(HttpHeaders.AUTHORIZATION, "Bearer " + t));
                    String requestId = MDC.get(RequestIdFilter.MDC_KEY);
                    if (requestId != null) {
                        request.getHeaders().set(RequestIdFilter.HEADER, requestId);
                    }
                    return execution.execute(request, body);
                })
                .build();
    }

    public static RestClient create(String baseUrl) {
        return create(baseUrl, Duration.ofSeconds(2), Duration.ofSeconds(5));
    }
}
