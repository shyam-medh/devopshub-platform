package com.devopshub.environment.service;

import com.devopshub.common.error.DevOpsHubException;
import com.devopshub.common.security.AuthenticatedUser;
import com.devopshub.common.security.CurrentUser;
import com.devopshub.environment.client.CatalogClient;
import com.devopshub.environment.client.ComponentRef;
import com.devopshub.environment.dto.EnvironmentRequest;
import com.devopshub.environment.dto.EnvironmentResponse;
import com.devopshub.environment.dto.EnvironmentUpdateRequest;
import com.devopshub.environment.dto.HealthCheckResponse;
import com.devopshub.environment.dto.StatusOverrideRequest;
import com.devopshub.environment.entity.Environment;
import com.devopshub.environment.entity.EnvironmentStatus;
import com.devopshub.environment.entity.EnvironmentType;
import com.devopshub.environment.entity.HealthCheck;
import com.devopshub.environment.probe.ProbeResult;
import com.devopshub.environment.probe.UrlGuard;
import com.devopshub.environment.repository.EnvironmentRepository;
import com.devopshub.environment.repository.HealthCheckRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Environment CRUD. Write methods are deliberately NOT transactional as a whole: they call catalog-service over HTTP
 * first, and a database connection must never be held during that call. Each repository call is its own short
 * transaction; races are caught by the unique constraint and optimistic locking.
 * Mutations require ADMIN or a maintainer of the component's owning team; the component
 * (and its owner) is looked up in catalog-service before the local transaction is opened.
 */
@Service
public class EnvironmentService {

    private static final String DEFAULT_HEALTH_PATH = "/actuator/health";

    private final EnvironmentRepository environments;
    private final HealthCheckRepository history;
    private final CatalogClient catalog;
    private final HealthCheckService healthChecks;
    private final HealthRecorder recorder;

    public EnvironmentService(EnvironmentRepository environments, HealthCheckRepository history, CatalogClient catalog,
                              HealthCheckService healthChecks, HealthRecorder recorder) {
        this.environments = environments;
        this.history = history;
        this.catalog = catalog;
        this.healthChecks = healthChecks;
        this.recorder = recorder;
    }

    @Transactional(readOnly = true)
    public List<EnvironmentResponse> listForComponent(Long componentId) {
        return environments.findByComponentIdOrderByType(componentId).stream().map(EnvironmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public Page<EnvironmentResponse> search(EnvironmentStatus status, EnvironmentType type, Long componentId, Pageable pageable) {
        return environments.search(status, type, componentId, pageable).map(EnvironmentResponse::from);
    }

    @Transactional(readOnly = true)
    public EnvironmentResponse get(Long id) {
        return EnvironmentResponse.from(find(id));
    }

    public EnvironmentResponse create(Long componentId, EnvironmentRequest request) {
        requireManageableComponent(componentId);
        UrlGuard.validate(request.serverUrl());
        if (environments.existsByComponentIdAndType(componentId, request.type())) {
            throw DevOpsHubException.conflict("ENVIRONMENT_EXISTS",
                    "Component already has a " + request.type() + " environment");
        }
        String path = request.healthCheckPath() == null || request.healthCheckPath().isBlank()
                ? DEFAULT_HEALTH_PATH : request.healthCheckPath();
        Environment env = new Environment(componentId, request.type(), request.serverUrl().trim(), path);
        return EnvironmentResponse.from(environments.save(env));
    }

    public EnvironmentResponse update(Long id, EnvironmentUpdateRequest request) {
        Environment env = find(id);
        requireManageableComponent(env.getComponentId());
        UrlGuard.validate(request.serverUrl());
        env.setServerUrl(request.serverUrl().trim());
        if (request.healthCheckPath() != null && !request.healthCheckPath().isBlank()) {
            env.setHealthCheckPath(request.healthCheckPath());
        }
        return EnvironmentResponse.from(environments.save(env));
    }

    public void delete(Long id) {
        Environment env = find(id);
        requireManageableComponent(env.getComponentId());
        environments.delete(env);
    }

    /** Runs a probe immediately (any authenticated user may trigger it). */
    public EnvironmentResponse checkNow(Long id) {
        find(id);
        return healthChecks.check(id, "ON_DEMAND").map(EnvironmentResponse::from)
                .orElseThrow(() -> DevOpsHubException.notFound("Environment not found with id " + id));
    }

    public EnvironmentResponse overrideStatus(Long id, StatusOverrideRequest request) {
        Environment env = find(id);
        requireManageableComponent(env.getComponentId());
        String message = request.reason() != null && !request.reason().isBlank()
                ? "Manual override: " + request.reason() : "Manual override";
        return recorder.record(id, new ProbeResult(request.status(), null, null, message), "MANUAL")
                .map(EnvironmentResponse::from)
                .orElseThrow(() -> DevOpsHubException.notFound("Environment not found with id " + id));
    }

    @Transactional(readOnly = true)
    public List<HealthCheckResponse> history(Long id, int limit) {
        find(id);
        int size = Math.min(Math.max(limit, 1), 200);
        return history.findByEnvironmentIdOrderByCheckedAtDesc(id, PageRequest.of(0, size)).stream()
                .map(HealthCheckResponse::from).toList();
    }

    private ComponentRef requireManageableComponent(Long componentId) {
        AuthenticatedUser user = CurrentUser.require();
        ComponentRef component = catalog.findComponent(componentId)
                .orElseThrow(() -> DevOpsHubException.notFound("Component not found with id " + componentId));
        if (component.isArchived()) {
            throw DevOpsHubException.unprocessable("COMPONENT_ARCHIVED", "Component is archived");
        }
        if (!user.isAdmin() && !user.isMaintainerOf(component.ownerTeamId())) {
            throw DevOpsHubException.forbidden("Only an ADMIN or a maintainer of the owning team can change environments");
        }
        return component;
    }

    private Environment find(Long id) {
        return environments.findById(id).orElseThrow(() -> DevOpsHubException.notFound("Environment not found with id " + id));
    }
}
