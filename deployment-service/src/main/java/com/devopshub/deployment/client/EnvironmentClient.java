package com.devopshub.deployment.client;

import com.devopshub.deployment.client.dto.EnvironmentDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Optional;
/**
 * REST Client: Synchronously communicates with environment-service over HTTP.
 * Uses Spring's modern fluent RestClient to verify environment existence and properties.
 */
@Component
public class EnvironmentClient {

    private static final Logger log = LoggerFactory.getLogger(EnvironmentClient.class);
    private final RestClient restClient;

    /**
     * Caption: Constructor Injection with Configured Base URL
     * Configures the RestClient with the remote environment-service base URL.
     *
     * @param environmentServiceUrl Configured service URL (default: http://localhost:8083)
     */
    public EnvironmentClient(@Value("${services.environment-service.url:http://localhost:8083}") String environmentServiceUrl) {
        this.restClient = RestClient.builder()
            .baseUrl(environmentServiceUrl)
            .build();
    }

    /**
     * Caption: Constructor for Unit Testing
     * Allows supplying a pre-configured or mocked RestClient.
     *
     * @param restClient Custom RestClient instance
     */
    public EnvironmentClient(RestClient restClient) {
        this.restClient = restClient;
    }

    /**
     * Caption: Fetch Environment by ID
     * Dispatches a GET request to /api/environments/{id} to retrieve environment details.
     *
     * @param environmentId The unique environment ID to verify
     * @return Optional containing EnvironmentDto if found, or empty if 404 Not Found
     */
    public Optional<EnvironmentDto> getEnvironmentById(Long environmentId) {
        try {
            EnvironmentDto environment = restClient.get()
                .uri("/api/environments/{id}", environmentId)
                .retrieve()
                .body(EnvironmentDto.class);
            return Optional.ofNullable(environment);
        } catch (HttpClientErrorException.NotFound ex) {
            log.warn("Environment not found with ID {} in environment-service", environmentId);
            return Optional.empty();
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode().value() == 404) {
                return Optional.empty();
            }
            log.error("Client error while fetching environment {}: {}", environmentId, ex.getMessage());
            throw ex;
        } catch (Exception ex) {
            log.error("Failed to connect to environment-service for environment ID {}: {}", environmentId, ex.getMessage());
            throw new RuntimeException("Unable to communicate with environment-service: " + ex.getMessage(), ex);
        }
    }
}
