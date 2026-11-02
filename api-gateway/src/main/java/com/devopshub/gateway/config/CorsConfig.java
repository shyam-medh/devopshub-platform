package com.devopshub.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Configuration: Cross-Origin Resource Sharing (CORS) rules.
 * Allows frontend developer portals and CLI dashboards to consume APIs across origins.
 */
@Configuration
public class CorsConfig {

    /**
     * Caption: Global CORS WebMvcConfigurer Bean
     * Configures universal CORS headers, permissible HTTP verbs, and exposed correlation headers.
     *
     * @return WebMvcConfigurer configured with global CORS mappings
     */
    @Bean
    public WebMvcConfigurer corsConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/**")
                    .allowedOriginPatterns("*")
                    .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                    .allowedHeaders("*")
                    .exposedHeaders("X-DevOpsHub-Request-Id", "Authorization")
                    .maxAge(3600);
            }
        };
    }
}

