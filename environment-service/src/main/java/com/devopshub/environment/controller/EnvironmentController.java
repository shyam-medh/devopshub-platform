package com.devopshub.environment.controller;

import com.devopshub.common.web.PageResponse;
import com.devopshub.environment.dto.EnvironmentRequest;
import com.devopshub.environment.dto.EnvironmentResponse;
import com.devopshub.environment.dto.EnvironmentUpdateRequest;
import com.devopshub.environment.dto.HealthCheckResponse;
import com.devopshub.environment.dto.StatusOverrideRequest;
import com.devopshub.environment.entity.EnvironmentStatus;
import com.devopshub.environment.entity.EnvironmentType;
import com.devopshub.environment.service.EnvironmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@Tag(name = "Environments")
public class EnvironmentController {

    private final EnvironmentService service;

    public EnvironmentController(EnvironmentService service) {
        this.service = service;
    }

    @GetMapping("/api/components/{componentId}/environments")
    public List<EnvironmentResponse> listForComponent(@PathVariable Long componentId) {
        return service.listForComponent(componentId);
    }

    @PostMapping("/api/components/{componentId}/environments")
    @Operation(summary = "Add an environment (ADMIN, or maintainer of the component's owning team)")
    public ResponseEntity<EnvironmentResponse> create(@PathVariable Long componentId,
                                                      @Valid @RequestBody EnvironmentRequest request) {
        EnvironmentResponse created = service.create(componentId, request);
        var location = ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/environments/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/api/environments")
    @Operation(summary = "Fleet view: filter environments by status, type or component (e.g. status=DOWN)")
    public PageResponse<EnvironmentResponse> search(
            @RequestParam(required = false) EnvironmentStatus status,
            @RequestParam(required = false) EnvironmentType type,
            @RequestParam(required = false) Long componentId,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return PageResponse.of(service.search(status, type, componentId, pageable), e -> e);
    }

    @GetMapping("/api/environments/{id}")
    public EnvironmentResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PutMapping("/api/environments/{id}")
    public EnvironmentResponse update(@PathVariable Long id, @Valid @RequestBody EnvironmentUpdateRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/api/environments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @PostMapping("/api/environments/{id}/check")
    @Operation(summary = "Probe the environment's health endpoint right now")
    public EnvironmentResponse check(@PathVariable Long id) {
        return service.checkNow(id);
    }

    @PatchMapping("/api/environments/{id}/status")
    @Operation(summary = "Manually override the status (replaced by the next scheduled probe)")
    public EnvironmentResponse overrideStatus(@PathVariable Long id, @Valid @RequestBody StatusOverrideRequest request) {
        return service.overrideStatus(id, request);
    }

    @GetMapping("/api/environments/{id}/health-history")
    public List<HealthCheckResponse> history(@PathVariable Long id, @RequestParam(defaultValue = "50") int limit) {
        return service.history(id, limit);
    }
}
