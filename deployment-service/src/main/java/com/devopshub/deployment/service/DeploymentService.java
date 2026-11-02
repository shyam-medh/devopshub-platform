package com.devopshub.deployment.service;

import com.devopshub.deployment.client.EnvironmentClient;
import com.devopshub.deployment.client.NotificationClient;
import com.devopshub.deployment.client.ProjectClient;
import com.devopshub.deployment.client.dto.EnvironmentDto;
import com.devopshub.deployment.client.dto.NotificationSendDto;
import com.devopshub.deployment.client.dto.ProjectDto;
import com.devopshub.deployment.dto.DeploymentResponse;
import com.devopshub.deployment.dto.DeploymentStatusUpdateRequest;
import com.devopshub.deployment.dto.DeploymentTriggerRequest;
import com.devopshub.deployment.entity.Deployment;
import com.devopshub.deployment.entity.enums.DeploymentStatus;
import com.devopshub.deployment.exception.InvalidDeploymentStateException;
import com.devopshub.deployment.exception.ResourceNotFoundException;
import com.devopshub.deployment.repository.DeploymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
/**
 * Service Layer: Encapsulates deployment pipeline orchestration, status lifecycle management,
 * and historical run queries across projects and environments.
 */
@Service
@Transactional
public class DeploymentService {

    private final DeploymentRepository deploymentRepository;
    private final ProjectClient projectClient;
    private final EnvironmentClient environmentClient;
    private final NotificationClient notificationClient;

    /**
     * Caption: Constructor Injection
     * Injects the DeploymentRepository and synchronous HTTP microservice client dependencies.
     */
    public DeploymentService(
            DeploymentRepository deploymentRepository,
            ProjectClient projectClient,
            EnvironmentClient environmentClient,
            NotificationClient notificationClient) {
        this.deploymentRepository = deploymentRepository;
        this.projectClient = projectClient;
        this.environmentClient = environmentClient;
        this.notificationClient = notificationClient;
    }

    /**
     * Caption: Trigger New Deployment with Cross-Service Verification
     * Validates project existence in project-service and environment existence in environment-service,
     * checks that the environment belongs to the requested project, and then persists a new execution run in PENDING status.
     *
     * @param request Validated payload containing project ID, environment ID, artifact version, and trigger metadata
     * @return DeploymentResponse The newly created deployment run details
     * @throws ResourceNotFoundException If the project or environment does not exist
     * @throws IllegalArgumentException If the environment does not belong to the given project
     */
    public DeploymentResponse triggerDeployment(DeploymentTriggerRequest request) {
        // Step 1: Validate project exists via project-service HTTP call
        ProjectDto project = projectClient.getProjectById(request.projectId())
            .orElseThrow(() -> new ResourceNotFoundException("Cannot trigger deployment: Project not found with ID: " + request.projectId()));

        // Step 2: Validate target environment exists via environment-service HTTP call
        EnvironmentDto environment = environmentClient.getEnvironmentById(request.environmentId())
            .orElseThrow(() -> new ResourceNotFoundException("Cannot trigger deployment: Environment not found with ID: " + request.environmentId()));

        // Step 3: Validate environment belongs to the target project
        if (!request.projectId().equals(environment.projectId())) {
            throw new IllegalArgumentException(
                "Environment " + request.environmentId() + " ('" + environment.name() + "') does not belong to Project " + request.projectId()
            );
        }

        // Step 4: Persist deployment record
        Deployment deployment = new Deployment(
            request.projectId(),
            request.environmentId(),
            request.artifactVersion(),
            request.triggeredBy(),
            request.description()
        );

        Deployment saved = deploymentRepository.save(deployment);
        return DeploymentResponse.from(saved);
    }

    /**
     * Caption: Fetch Deployment by ID
     * Retrieves an individual deployment execution record by its primary key ID.
     *
     * @param id The deployment record identifier
     * @return DeploymentResponse The mapped deployment details
     * @throws ResourceNotFoundException If the deployment does not exist
     */
    @Transactional(readOnly = true)
    public DeploymentResponse getDeploymentById(Long id) {
        return deploymentRepository.findById(id)
            .map(DeploymentResponse::from)
            .orElseThrow(() -> new ResourceNotFoundException("Deployment not found with ID: " + id));
    }

    /**
     * Caption: List Deployments by Project ID
     * Retrieves the complete deployment release history for a specific project, ordered newest first.
     *
     * @param projectId The project ID from project-service
     * @return List of DeploymentResponse objects
     */
    @Transactional(readOnly = true)
    public List<DeploymentResponse> getDeploymentsByProjectId(Long projectId) {
        return deploymentRepository.findByProjectIdOrderByCreatedAtDesc(projectId)
            .stream()
            .map(DeploymentResponse::from)
            .toList();
    }

    /**
     * Caption: List Deployments by Environment ID
     * Retrieves all deployment executions targeting a specific runtime environment.
     *
     * @param environmentId The target environment ID from environment-service
     * @return List of DeploymentResponse objects
     */
    @Transactional(readOnly = true)
    public List<DeploymentResponse> getDeploymentsByEnvironmentId(Long environmentId) {
        return deploymentRepository.findByEnvironmentId(environmentId)
            .stream()
            .map(DeploymentResponse::from)
            .toList();
    }

    /**
     * Caption: Update Deployment Status & Transition Timestamps
     * Transitions an active deployment run to a new lifecycle state (e.g. IN_PROGRESS, DEPLOYED, FAILED)
     * and automatically calculates startedAt and completedAt execution timestamps.
     *
     * @param id The ID of the deployment to update
     * @param request The status update request payload
     * @return DeploymentResponse The updated deployment run state
     * @throws ResourceNotFoundException If the deployment does not exist
     * @throws InvalidDeploymentStateException If an illegal status transition is requested on a finished run
     */
    public DeploymentResponse updateDeploymentStatus(Long id, DeploymentStatusUpdateRequest request) {
        Deployment deployment = deploymentRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Deployment not found with ID: " + id));

        DeploymentStatus current = deployment.getStatus();
        DeploymentStatus target = request.status();

        // Enforce state transition rules: Completed runs cannot transition back to active
        if ((current == DeploymentStatus.DEPLOYED || current == DeploymentStatus.FAILED || current == DeploymentStatus.CANCELLED)
                && (target == DeploymentStatus.PENDING || target == DeploymentStatus.IN_PROGRESS)) {
            throw new InvalidDeploymentStateException(
                "Cannot transition finished deployment " + id + " from " + current + " to " + target
            );
        }

        deployment.setStatus(target);

        // Record startedAt timestamp when transitioning to IN_PROGRESS
        if (target == DeploymentStatus.IN_PROGRESS && deployment.getStartedAt() == null) {
            deployment.setStartedAt(Instant.now());
        }

        // Record completedAt timestamp when entering a terminal state
        if (target == DeploymentStatus.DEPLOYED || target == DeploymentStatus.FAILED || target == DeploymentStatus.CANCELLED || target == DeploymentStatus.ROLLED_BACK) {
            if (deployment.getCompletedAt() == null) {
                deployment.setCompletedAt(Instant.now());
            }
        }

        // Update description / failure notes if supplied
        if (request.description() != null && !request.description().isBlank()) {
            deployment.setDescription(request.description());
        }

        Deployment updated = deploymentRepository.save(deployment);

        // Step 5: Notify notification-service when reaching a terminal state
        if (target == DeploymentStatus.DEPLOYED || target == DeploymentStatus.FAILED || target == DeploymentStatus.CANCELLED) {
            dispatchDeploymentNotification(updated);
        }

        return DeploymentResponse.from(updated);
    }

    /**
     * Caption: Dispatch Alert to Notification Service
     * Formats an alert message and triggers notification-service asynchronously/synchronously.
     *
     * @param deployment The updated deployment entity
     */
    private void dispatchDeploymentNotification(Deployment deployment) {
        String title = "Deployment #" + deployment.getId() + " - " + deployment.getStatus();
        String message = String.format(
            "Deployment %d for project %d on environment %d has reached status %s (Artifact: %s). Triggered by: %s.",
            deployment.getId(),
            deployment.getProjectId(),
            deployment.getEnvironmentId(),
            deployment.getStatus(),
            deployment.getArtifactVersion(),
            deployment.getTriggeredBy()
        );

        NotificationSendDto alert = new NotificationSendDto(
            deployment.getTriggeredBy(),
            title,
            message,
            "IN_APP"
        );
        notificationClient.sendNotification(alert);
    }
}
