package com.devopshub.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entrypoint: DevOpsHub API Gateway Application.
 * Central reverse proxy, routing incoming client traffic across all backend microservices on Port 8080.
 */
@SpringBootApplication
public class ApiGatewayApplication {

    /**
     * Caption: Main Application Bootstrap
     * Launches the Spring Boot API Gateway application on port 8080.
     *
     * @param args Command-line arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}

