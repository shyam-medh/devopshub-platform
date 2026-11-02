package com.devopshub.gateway.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration: OpenAPI 3 documentation for DevOpsHub API Gateway.
 */
@Configuration
public class OpenApiConfig {

    /**
     * Caption: Gateway OpenAPI Specification Bean
     * Documents API Gateway routing specifications, upstream proxies, and correlation headers.
     *
     * @return OpenAPI custom specification metadata
     */
    @Bean
    public OpenAPI gatewayOpenAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("DevOpsHub API Gateway")
                .description("Central ingress proxy routing traffic to auth, project, environment, deployment, and notification services")
                .version("1.0.0")
                .contact(new Contact()
                    .name("DevOpsHub Core Platform Team")
                    .email("platform-leads@devopshub.internal")));
    }
}

