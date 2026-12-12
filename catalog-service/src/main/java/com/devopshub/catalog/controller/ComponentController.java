package com.devopshub.catalog.controller;

import com.devopshub.catalog.dto.ComponentRequest;
import com.devopshub.catalog.dto.ComponentResponse;
import com.devopshub.catalog.dto.DependenciesRequest;
import com.devopshub.catalog.dto.ImpactResponse;
import com.devopshub.catalog.dto.ImportRequest;
import com.devopshub.catalog.dto.ImportResponse;
import com.devopshub.catalog.dto.StatusRequest;
import com.devopshub.catalog.entity.ComponentKind;
import com.devopshub.catalog.entity.ComponentStatus;
import com.devopshub.catalog.entity.Lifecycle;
import com.devopshub.catalog.service.ComponentService;
import com.devopshub.catalog.service.ComponentSpecs;
import com.devopshub.catalog.service.ImportService;
import com.devopshub.common.web.PageResponse;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/components")
@Tag(name = "Components")
public class ComponentController {

    private final ComponentService componentService;
    private final ImportService importService;

    public ComponentController(ComponentService componentService, ImportService importService) {
        this.componentService = componentService;
        this.importService = importService;
    }

    @GetMapping
    @Operation(summary = "Search the catalog (archived components are hidden unless includeArchived=true or status=ARCHIVED)")
    public PageResponse<ComponentResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) ComponentKind kind,
            @RequestParam(required = false) Lifecycle lifecycle,
            @RequestParam(required = false) ComponentStatus status,
            @RequestParam(required = false) Long ownerTeamId,
            @RequestParam(required = false) Long systemId,
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "false") boolean includeArchived,
            @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        var specs = new ComponentSpecs(q, kind, lifecycle, status, ownerTeamId, systemId, tag, includeArchived);
        return PageResponse.of(componentService.search(specs, pageable), c -> c);
    }

    @GetMapping("/{id}")
    public ComponentResponse get(@PathVariable Long id) {
        return componentService.get(id);
    }

    @GetMapping("/slug/{slug}")
    public ComponentResponse getBySlug(@PathVariable String slug) {
        return componentService.getBySlug(slug);
    }

    @PostMapping
    @Operation(summary = "Register a component (ADMIN, or maintainer of the owning team)")
    public ResponseEntity<ComponentResponse> create(@Valid @RequestBody ComponentRequest request) {
        ComponentResponse created = componentService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public ComponentResponse update(@PathVariable Long id, @Valid @RequestBody ComponentRequest request) {
        return componentService.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public ComponentResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        return componentService.changeStatus(id, request.status());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Archive a component (soft delete)")
    public void archive(@PathVariable Long id) {
        componentService.changeStatus(id, ComponentStatus.ARCHIVED);
    }

    @GetMapping("/{id}/dependencies")
    public List<ComponentResponse> dependencies(@PathVariable Long id) {
        return componentService.dependencies(id);
    }

    @PutMapping("/{id}/dependencies")
    @Operation(summary = "Replace the set of components this component depends on (cycle-checked)")
    public List<ComponentResponse> setDependencies(@PathVariable Long id, @Valid @RequestBody DependenciesRequest request) {
        return componentService.setDependencies(id, request.componentIds());
    }

    @GetMapping("/{id}/dependents")
    public List<ComponentResponse> dependents(@PathVariable Long id) {
        return componentService.dependents(id);
    }

    @GetMapping("/{id}/impact")
    @Operation(summary = "Blast radius: everything that directly or transitively depends on this component")
    public ImpactResponse impact(@PathVariable Long id) {
        return componentService.impact(id);
    }

    @PostMapping("/import")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a component from catalog-info.yaml in a GitHub repository")
    public ImportResponse importFromGitHub(@Valid @RequestBody ImportRequest request) {
        return importService.importFromGitHub(request);
    }
}
