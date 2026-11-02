package com.devopshub.deployment.client;

import com.devopshub.deployment.client.dto.ProjectDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * REST Client: Synchronously communicates with project-service over HTTP.
 * Uses Spring's modern fluent RestClient to verify project existence and metadata.
 */
@Component
public class ProjectClient {

    private static final Logger log = LoggerFactory.getLogger(ProjectClient.class);
    private final RestClient restClient;

    /**
     * Caption: Constructor Injection with Configured Base URL
     * Configures the RestClient with the remote project-service base URL.
     *
     * @param projectServiceUrl Configured service URL (default: http://localhost:8081)
     */
    public ProjectClient(@Value("${services.project-service.url:http://localhost:8081}") String projectServiceUrl) {
        this.restClient = RestClient.builder()
            .baseUrl(projectServiceUrl)
            .build();
    }

    /**
     * Caption: Package-private Constructor for Unit Testing
     * Allows supplying a pre-configured or mocked RestClient.
     *
     * @param restClient Custom RestClient instance
     */
    public ProjectClient(RestClient restClient) {
        this.restClient = restClient;
    }

    /**
     * Caption: Fetch Project by ID
     * Dispatches a GET request to /api/projects/{id} to retrieve project metadata.
     *
     * @param projectId The unique project ID to verify
     * @return Optional containing ProjectDto if found, or empty if 404 Not Found
     */
    public Optional<ProjectDto> getProjectById(Long projectId) {
        try {
            ProjectDto project = restClient.get()
                .uri("/api/projects/{id}", projectId)
                .retrieve()
                .body(ProjectDto.class);
            return Optional.ofNullable(project);
        } catch (HttpClientErrorException.NotFound ex) {
            log.warn("Project not found with ID {} in project-service", projectId);
            return Optional.empty();
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode().value() == 404) {
                return Optional.empty();
            }
            log.error("Client error while fetching project {}: {}", projectId, ex.getMessage());
            throw ex;
        } catch (Exception ex) {
            log.error("Failed to connect to project-service for project ID {}: {}", projectId, ex.getMessage());
            throw new RuntimeException("Unable to communicate with project-service: " + ex.getMessage(), ex);
        }
    }
}

