package com.devopshub.deployment.controller;

import com.devopshub.common.web.PageResponse;
import com.devopshub.deployment.dto.DeploymentEventResponse;
import com.devopshub.deployment.dto.DeploymentResponse;
import com.devopshub.deployment.dto.TransitionRequest;
import com.devopshub.deployment.dto.TriggerRequest;
import com.devopshub.deployment.entity.DeploymentStatus;
import com.devopshub.deployment.service.DeploymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@Tag(name = "Deployments")
public class DeploymentController {

    private final DeploymentService service;

    public DeploymentController(DeploymentService service) {
        this.service = service;
    }

    @PostMapping("/api/components/{componentId}/deployments")
    @Operation(summary = "Trigger a deployment (PRODUCTION needs ADMIN/maintainer; DEV/STAGING any owning-team member)")
    public ResponseEntity<DeploymentResponse> trigger(@PathVariable Long componentId, @Valid @RequestBody TriggerRequest request) {
        DeploymentResponse created = service.trigger(componentId, request);
        var location = ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/deployments/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/api/components/{componentId}/deployments")
    public PageResponse<DeploymentResponse> history(
            @PathVariable Long componentId,
            @RequestParam(required = false) Long environmentId,
            @RequestParam(required = false) DeploymentStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(service.list(componentId, environmentId, status, pageable), d -> d);
    }

    @GetMapping("/api/components/{componentId}/deployments/current")
    @Operation(summary = "What is running where: latest successful deployment per environment")
    public List<DeploymentResponse> current(@PathVariable Long componentId) {
        return service.current(componentId);
    }

    @GetMapping("/api/deployments/{id}")
    public DeploymentResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/api/deployments/{id}/events")
    @Operation(summary = "Audit trail and pipeline log of a deployment")
    public List<DeploymentEventResponse> events(@PathVariable Long id) {
        return service.events(id);
    }

    @PostMapping("/api/deployments/{id}/cancel")
    public DeploymentResponse cancel(@PathVariable Long id) {
        return service.cancel(id);
    }

    @PostMapping("/api/deployments/{id}/rollback")
    @Operation(summary = "Roll the environment back to the previous successful version")
    public ResponseEntity<DeploymentResponse> rollback(@PathVariable Long id) {
        DeploymentResponse created = service.rollback(id);
        var location = ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/deployments/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PostMapping("/api/deployments/{id}/transition")
    @Operation(summary = "ADMIN: manually move a deployment along the state machine")
    public DeploymentResponse transition(@PathVariable Long id, @Valid @RequestBody TransitionRequest request) {
        return service.transition(id, request);
    }
}
