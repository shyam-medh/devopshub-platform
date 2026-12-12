package com.devopshub.deployment.service;

import com.devopshub.common.error.DevOpsHubException;
import com.devopshub.common.security.AuthenticatedUser;
import com.devopshub.common.security.CurrentUser;
import com.devopshub.deployment.client.ComponentRef;
import com.devopshub.deployment.client.EnvironmentRef;
import com.devopshub.deployment.client.PeerServices;
import com.devopshub.deployment.dto.DeploymentEventResponse;
import com.devopshub.deployment.dto.DeploymentResponse;
import com.devopshub.deployment.dto.TransitionRequest;
import com.devopshub.deployment.dto.TriggerRequest;
import com.devopshub.deployment.entity.Deployment;
import com.devopshub.deployment.entity.DeploymentStatus;
import com.devopshub.deployment.pipeline.PipelineRunner;
import com.devopshub.deployment.repository.DeploymentEventRepository;
import com.devopshub.deployment.repository.DeploymentRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Orchestration and authorization. Methods that call peer services over HTTP are intentionally not transactional;
 * state changes go through {@link DeploymentLifecycle}, which owns the short transactions.
 */
@Service
public class DeploymentService {

    private static final Set<DeploymentStatus> ACTIVE = EnumSet.of(DeploymentStatus.PENDING, DeploymentStatus.IN_PROGRESS);

    private final DeploymentRepository deployments;
    private final DeploymentEventRepository events;
    private final DeploymentLifecycle lifecycle;
    private final PeerServices peers;
    private final PipelineRunner runner;

    public DeploymentService(DeploymentRepository deployments, DeploymentEventRepository events,
                             DeploymentLifecycle lifecycle, PeerServices peers, PipelineRunner runner) {
        this.deployments = deployments;
        this.events = events;
        this.lifecycle = lifecycle;
        this.peers = peers;
        this.runner = runner;
    }

    public DeploymentResponse trigger(Long componentId, TriggerRequest request) {
        AuthenticatedUser user = CurrentUser.require();
        ComponentRef component = requireActiveComponent(componentId);
        EnvironmentRef env = peers.findEnvironment(request.environmentId())
                .orElseThrow(() -> DevOpsHubException.notFound("Environment not found with id " + request.environmentId()));
        if (!componentId.equals(env.componentId())) {
            throw DevOpsHubException.unprocessable("ENVIRONMENT_MISMATCH",
                    "Environment " + env.id() + " does not belong to component " + componentId);
        }

        boolean maintainer = isMaintainer(user, component);
        if (env.isProduction() && !maintainer) {
            throw DevOpsHubException.forbidden("Only an ADMIN or a maintainer of the owning team can deploy to PRODUCTION");
        }
        if (!maintainer && !user.isMemberOf(component.ownerTeamId())) {
            throw DevOpsHubException.forbidden("Only members of the owning team can deploy this component");
        }
        if (env.isDown()) {
            if (!request.forced()) {
                throw DevOpsHubException.unprocessable("ENVIRONMENT_DOWN",
                        "The environment is DOWN. Fix it first, or set force=true (maintainers only).");
            }
            if (!maintainer) {
                throw DevOpsHubException.forbidden("Only an ADMIN or a maintainer can force a deployment to a DOWN environment");
            }
        }
        failIfBusy(env.id());

        Deployment deployment = new Deployment(componentId, env.id(), env.type(), request.versionLabel(),
                request.commitHash() == null ? null : request.commitHash().toLowerCase(Locale.ROOT),
                request.branch() == null || request.branch().isBlank() ? "main" : request.branch().trim(),
                user.id(), user.username(), request.notes(), null);
        Deployment saved = saveOrConflict(() -> lifecycle.create(deployment, user.username(),
                "Deployment of " + request.versionLabel() + " requested" + (request.forced() ? " (forced)" : "")));
        runner.run(saved.getId());
        return DeploymentResponse.from(saved);
    }

    public DeploymentResponse cancel(Long id) {
        AuthenticatedUser user = CurrentUser.require();
        Deployment d = find(id);
        ComponentRef component = peers.findComponent(d.getComponentId()).orElse(null);
        boolean allowed = user.isAdmin() || user.id().equals(d.getTriggeredByUserId())
                || (component != null && isMaintainer(user, component));
        if (!allowed) {
            throw DevOpsHubException.forbidden("Only the person who triggered the deployment, a maintainer or an ADMIN can cancel it");
        }
        return DeploymentResponse.from(lifecycle.transition(id, DeploymentStatus.CANCELLED, "Cancelled by " + user.username(), user.username()));
    }

    /** Rolls the environment back to the previous successful version. */
    public DeploymentResponse rollback(Long id) {
        AuthenticatedUser user = CurrentUser.require();
        Deployment target = find(id);
        ComponentRef component = requireActiveComponent(target.getComponentId());
        if (!isMaintainer(user, component)) {
            throw DevOpsHubException.forbidden("Only an ADMIN or a maintainer of the owning team can roll back");
        }
        if (target.getStatus() != DeploymentStatus.SUCCEEDED) {
            throw DevOpsHubException.unprocessable("NOT_ROLLBACKABLE", "Only a SUCCEEDED deployment can be rolled back");
        }
        List<Deployment> succeeded = deployments.findByEnvironmentIdAndStatusOrderByCreatedAtDesc(
                target.getEnvironmentId(), DeploymentStatus.SUCCEEDED);
        if (succeeded.isEmpty() || !succeeded.get(0).getId().equals(target.getId())) {
            throw DevOpsHubException.unprocessable("NOT_CURRENT", "Only the deployment currently running can be rolled back");
        }
        Deployment previous = succeeded.stream().skip(1)
                .filter(d -> !d.getVersionLabel().equals(target.getVersionLabel())).findFirst()
                .orElseThrow(() -> DevOpsHubException.unprocessable("NO_PREVIOUS_VERSION",
                        "There is no earlier successful version to roll back to"));
        failIfBusy(target.getEnvironmentId());

        Deployment replacement = new Deployment(target.getComponentId(), target.getEnvironmentId(), target.getEnvironmentType(),
                previous.getVersionLabel(), previous.getCommitHash(), previous.getBranch(),
                user.id(), user.username(), "Rollback of #" + target.getId(), target.getId());
        Deployment saved = saveOrConflict(() -> lifecycle.rollback(target.getId(), replacement, user.username()));
        runner.run(saved.getId());
        return DeploymentResponse.from(saved);
    }

    /** ADMIN-only manual status move (e.g. completing a run driven by an external system). */
    public DeploymentResponse transition(Long id, TransitionRequest request) {
        AuthenticatedUser user = CurrentUser.require();
        if (!user.isAdmin()) {
            throw DevOpsHubException.forbidden("Only an ADMIN can change a deployment's status manually");
        }
        String message = request.message() != null && !request.message().isBlank() ? request.message() : "Manual transition";
        return DeploymentResponse.from(lifecycle.transition(id, request.to(), message, user.username()));
    }

    @Transactional(readOnly = true)
    public Page<DeploymentResponse> list(Long componentId, Long environmentId, DeploymentStatus status, Pageable pageable) {
        return deployments.search(componentId, environmentId, status, pageable).map(DeploymentResponse::from);
    }

    @Transactional(readOnly = true)
    public List<DeploymentResponse> current(Long componentId) {
        return deployments.findCurrentByComponent(componentId).stream().map(DeploymentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DeploymentResponse get(Long id) {
        return DeploymentResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public List<DeploymentEventResponse> events(Long id) {
        find(id);
        return events.findByDeploymentIdOrderByIdAsc(id).stream().map(DeploymentEventResponse::from).toList();
    }

    private ComponentRef requireActiveComponent(Long componentId) {
        ComponentRef component = peers.findComponent(componentId)
                .orElseThrow(() -> DevOpsHubException.notFound("Component not found with id " + componentId));
        if (component.isArchived()) {
            throw DevOpsHubException.unprocessable("COMPONENT_ARCHIVED", "Component is archived and cannot be deployed");
        }
        return component;
    }

    private static boolean isMaintainer(AuthenticatedUser user, ComponentRef component) {
        return user.isAdmin() || user.isMaintainerOf(component.ownerTeamId());
    }

    private void failIfBusy(Long environmentId) {
        if (deployments.existsByEnvironmentIdAndStatusIn(environmentId, ACTIVE)) {
            throw busy();
        }
    }

    private static DevOpsHubException busy() {
        return DevOpsHubException.conflict("DEPLOYMENT_IN_PROGRESS", "Another deployment is already running in this environment");
    }

    /** The partial unique index is the real guard; this turns a lost race into a clean 409. */
    private static Deployment saveOrConflict(java.util.function.Supplier<Deployment> action) {
        try {
            return action.get();
        } catch (DataIntegrityViolationException ex) {
            throw busy();
        }
    }

    private Deployment find(Long id) {
        return deployments.findById(id).orElseThrow(() -> DevOpsHubException.notFound("Deployment not found with id " + id));
    }
}
