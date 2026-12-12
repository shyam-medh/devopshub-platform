package com.devopshub.catalog.service;

import com.devopshub.catalog.dto.SystemRequest;
import com.devopshub.catalog.dto.SystemResponse;
import com.devopshub.catalog.entity.CatalogSystem;
import com.devopshub.catalog.repository.ComponentRepository;
import com.devopshub.catalog.repository.SystemRepository;
import com.devopshub.common.error.DevOpsHubException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SystemService {

    private final SystemRepository systems;
    private final ComponentRepository components;

    public SystemService(SystemRepository systems, ComponentRepository components) {
        this.systems = systems;
        this.components = components;
    }

    @Transactional(readOnly = true)
    public Page<SystemResponse> list(Pageable pageable) {
        return systems.findAll(pageable).map(s -> SystemResponse.from(s, components.countBySystemId(s.getId())));
    }

    @Transactional(readOnly = true)
    public SystemResponse get(Long id) {
        CatalogSystem system = find(id);
        return SystemResponse.from(system, components.countBySystemId(id));
    }

    public SystemResponse create(SystemRequest request) {
        CatalogAccess.requireManage(request.ownerTeamId());
        String name = request.name().trim();
        if (systems.existsByNameIgnoreCase(name)) {
            throw DevOpsHubException.conflict("SYSTEM_NAME_TAKEN", "System '" + name + "' already exists");
        }
        String slug = request.slug() != null && !request.slug().isBlank() ? request.slug() : Slugs.from(name);
        if (slug.isBlank() || systems.existsBySlug(slug)) {
            throw DevOpsHubException.conflict("SYSTEM_SLUG_TAKEN", "Slug '" + slug + "' is not available; provide a different slug");
        }
        return SystemResponse.from(
                systems.save(new CatalogSystem(name, slug, request.description(), request.ownerTeamId())), 0);
    }

    public SystemResponse update(Long id, SystemRequest request) {
        CatalogSystem system = find(id);
        CatalogAccess.requireManage(system.getOwnerTeamId());
        String name = request.name().trim();
        if (!system.getName().equalsIgnoreCase(name) && systems.existsByNameIgnoreCase(name)) {
            throw DevOpsHubException.conflict("SYSTEM_NAME_TAKEN", "System '" + name + "' already exists");
        }
        system.setName(name);
        system.setDescription(request.description());
        if (request.ownerTeamId() != null || system.getOwnerTeamId() == null) {
            CatalogAccess.requireManage(request.ownerTeamId());
            system.setOwnerTeamId(request.ownerTeamId());
        }
        return SystemResponse.from(systems.save(system), components.countBySystemId(id));
    }

    public void delete(Long id) {
        CatalogSystem system = find(id);
        CatalogAccess.requireManage(system.getOwnerTeamId());
        if (components.countBySystemId(id) > 0) {
            throw DevOpsHubException.unprocessable("SYSTEM_NOT_EMPTY", "Move or archive the system's components first");
        }
        systems.delete(system);
    }

    private CatalogSystem find(Long id) {
        return systems.findById(id).orElseThrow(() -> DevOpsHubException.notFound("System not found with id " + id));
    }
}
