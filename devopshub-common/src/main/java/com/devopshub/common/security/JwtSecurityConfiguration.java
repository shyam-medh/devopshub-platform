package com.devopshub.common.security;

import com.devopshub.common.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

import java.io.IOException;
import java.time.Instant;

/**
 * Stateless JWT resource-server security shared by all services.
 * Public paths are configured with {@code devopshub.security.public-paths} (comma separated);
 * Swagger, OpenAPI and basic actuator probes are always public.
 */
@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(JwtProperties.class)
public class JwtSecurityConfiguration {

    @Bean
    public JwtService jwtService(JwtProperties properties) {
        return new JwtService(properties);
    }

    /** Stops Spring Boot from creating its default in-memory user with a generated password. */
    @Bean
    @ConditionalOnMissingBean(UserDetailsService.class)
    public UserDetailsService noPasswordLoginUserDetailsService() {
        return username -> {
            throw new UsernameNotFoundException("Password login is not supported by this service");
        };
    }

    @Bean
    @ConditionalOnMissingBean(SecurityFilterChain.class)
    public SecurityFilterChain devopsHubSecurityFilterChain(
            HttpSecurity http,
            JwtService jwtService,
            @Qualifier("corsConfigurationSource") ObjectProvider<CorsConfigurationSource> corsSource,
            @Value("${devopshub.security.public-paths:}") String[] publicPaths) throws Exception {
        corsSource.ifAvailable(source -> {
            try {
                http.cors(c -> c.configurationSource(source));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus",
                                "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(publicPaths).permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(new JwtAuthenticationFilter(jwtService), UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(unauthorizedEntryPoint())
                        .accessDeniedHandler(forbiddenHandler()));
        return http.build();
    }

    private static AuthenticationEntryPoint unauthorizedEntryPoint() {
        return (request, response, ex) -> writeError(response, 401, "Unauthorized", "UNAUTHORIZED",
                "Authentication is required or the token is invalid/expired", request.getRequestURI());
    }

    private static AccessDeniedHandler forbiddenHandler() {
        return (request, response, ex) -> writeError(response, 403, "Forbidden", "FORBIDDEN",
                "You do not have permission to perform this action", request.getRequestURI());
    }

    private static void writeError(HttpServletResponse response, int status, String error, String code,
                                   String message, String path) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        response.getWriter().write("{\"timestamp\":\"" + Instant.now() + "\",\"status\":" + status
                + ",\"error\":\"" + error + "\",\"code\":\"" + code + "\",\"message\":\"" + message
                + "\",\"path\":\"" + escape(path) + "\""
                + (requestId != null ? ",\"requestId\":\"" + escape(requestId) + "\"" : "") + "}");
    }

    private static String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
