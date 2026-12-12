package com.devopshub.catalog.service;

import com.devopshub.catalog.dto.ComponentRequest;
import com.devopshub.catalog.dto.ComponentResponse;
import com.devopshub.catalog.dto.ImpactResponse;
import com.devopshub.catalog.entity.CatalogSystem;
import com.devopshub.catalog.entity.Component;
import com.devopshub.catalog.entity.ComponentStatus;
import com.devopshub.catalog.entity.Lifecycle;
import com.devopshub.catalog.repository.ComponentRepository;
import com.devopshub.catalog.repository.SystemRepository;
import com.devopshub.common.error.DevOpsHubException;
import com.devopshub.common.security.AuthenticatedUser;
import com.devopshub.common.security.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class ComponentService {

    private static final int MAX_IMPACT_DEPTH = 10;

    private final ComponentRepository components;
    private final SystemRepository systems;

    public ComponentService(ComponentRepository components, SystemRepository systems) {
        this.components = components;
        this.systems = systems;
    }

    @Transactional(readOnly = true)
    public Page<ComponentResponse> search(ComponentSpecs specs, Pageable pageable) {
        return components.findAll(specs.toSpecification(), pageable).map(ComponentResponse::from);
    }

    @Transactional(readOnly = true)
    public ComponentResponse get(Long id) {
        return ComponentResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public ComponentResponse getBySlug(String slug) {
        return ComponentResponse.from(components.findBySlug(slug)
                .orElseThrow(() -> DevOpsHubException.notFound("Component not found with slug '" + slug + "'")));
    }

    public ComponentResponse create(ComponentRequest request) {
        AuthenticatedUser user = CatalogAccess.requireManage(request.ownerTeamId());
        String name = request.name().trim();
        if (components.existsByNameIgnoreCase(name)) {
            throw DevOpsHubException.conflict("COMPONENT_NAME_TAKEN", "Component '" + name + "' already exists");
        }
        String slug = request.slug() != null && !request.slug().isBlank() ? request.slug() : Slugs.from(name);
        if (slug.isBlank()) {
            throw DevOpsHubException.badRequest("INVALID_NAME", "Name must contain letters or digits");
        }
        if (components.existsBySlug(slug)) {
            throw DevOpsHubException.conflict("COMPONENT_SLUG_TAKEN", "Slug '" + slug + "' is already in use; provide a different slug");
        }
        Component component = new Component(name, slug, user.username());
        apply(component, request);
        return ComponentResponse.from(components.save(component));
    }

    public ComponentResponse update(Long id, ComponentRequest request) {
        Component component = find(id);
        assertEditable(component);
        AuthenticatedUser user = CatalogAccess.requireManage(component.getOwnerTeamId());
        if (request.version() != null && request.version() != component.getVersion()) {
            throw DevOpsHubException.conflict("CONCURRENT_MODIFICATION",
                    "The component was modified by someone else. Reload and retry.");
        }
        String name = request.name().trim();
        if (!component.getName().equalsIgnoreCase(name) && components.existsByNameIgnoreCase(name)) {
            throw DevOpsHubException.conflict("COMPONENT_NAME_TAKEN", "Component '" + name + "' already exists");
        }
        Long newOwner = request.ownerTeamId();
        boolean ownerChanged = newOwner == null ? component.getOwnerTeamId() != null : !newOwner.equals(component.getOwnerTeamId());
        if (ownerChanged && !user.isAdmin() && !user.isMaintainerOf(newOwner)) {
            throw DevOpsHubException.forbidden("You can only transfer ownership to a team you maintain");
        }
        component.setName(name);
        apply(component, request);
        return ComponentResponse.from(components.save(component));
    }

    public ComponentResponse changeStatus(Long id, ComponentStatus status) {
        Component component = find(id);
        CatalogAccess.requireManage(component.getOwnerTeamId());
        component.setStatus(status);
        return ComponentResponse.from(components.save(component));
    }

    /** Replaces the dependency set after checking for self references, archived targets and cycles. */
    public List<ComponentResponse> setDependencies(Long id, Set<Long> dependencyIds) {
        Component component = find(id);
        assertEditable(component);
        CatalogAccess.requireManage(component.getOwnerTeamId());
        if (dependencyIds.contains(id)) {
            throw DevOpsHubException.unprocessable("SELF_DEPENDENCY", "A component cannot depend on itself");
        }
        List<Component> targets = components.findAllByIdIn(dependencyIds);
        if (targets.size() != dependencyIds.size()) {
            Set<Long> found = targets.stream().map(Component::getId).collect(Collectors.toSet());
            Set<Long> missing = new HashSet<>(dependencyIds);
            missing.removeAll(found);
            throw DevOpsHubException.notFound("Components not found: " + missing);
        }
        for (Component target : targets) {
            if (target.isArchived()) {
                throw DevOpsHubException.unprocessable("ARCHIVED_DEPENDENCY",
                        "Cannot depend on archived component '" + target.getName() + "'");
            }
            if (reachable(target.getId(), id)) {
                throw DevOpsHubException.unprocessable("DEPENDENCY_CYCLE",
                        "Adding '" + target.getName() + "' would create a dependency cycle");
            }
        }
        component.getDependencies().clear();
        component.getDependencies().addAll(targets);
        components.save(component);
        return components.findDependencies(id).stream().map(ComponentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ComponentResponse> dependencies(Long id) {
        find(id);
        return components.findDependencies(id).stream().map(ComponentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ComponentResponse> dependents(Long id) {
        find(id);
        return components.findDependents(id).stream().map(ComponentResponse::from).toList();
    }

    /** Breadth-first walk of everything that depends (directly or not) on this component. */
    @Transactional(readOnly = true)
    public ImpactResponse impact(Long id) {
        find(id);
        Map<Long, ImpactResponse.ImpactedComponent> result = new LinkedHashMap<>();
        Deque<long[]> queue = new ArrayDeque<>();
        queue.add(new long[]{id, 0});
        Set<Long> seen = new HashSet<>(Set.of(id));
        while (!queue.isEmpty()) {
            long[] current = queue.poll();
            int depth = (int) current[1] + 1;
            if (depth > MAX_IMPACT_DEPTH) {
                continue;
            }
            for (Component dependent : components.findDependents(current[0])) {
                if (seen.add(dependent.getId())) {
                    result.put(dependent.getId(), new ImpactResponse.ImpactedComponent(
                            dependent.getId(), dependent.getName(), dependent.getSlug(), depth));
                    queue.add(new long[]{dependent.getId(), depth});
                }
            }
        }
        return new ImpactResponse(id, new ArrayList<>(result.values()));
    }

    /** True if {@code from} transitively depends on {@code target}. */
    private boolean reachable(Long from, Long target) {
        Deque<Long> stack = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        stack.push(from);
        while (!stack.isEmpty()) {
            Long current = stack.pop();
            if (current.equals(target)) {
                return true;
            }
            if (seen.add(current)) {
                components.findDependencyIds(current).forEach(stack::push);
            }
        }
        return false;
    }

    private void apply(Component component, ComponentRequest request) {
        component.setDescription(request.description());
        component.setKind(request.kind());
        component.setLifecycle(request.lifecycle() != null ? request.lifecycle() : Lifecycle.EXPERIMENTAL);
        component.setGitRepoUrl(request.gitRepoUrl().trim());
        component.setDefaultBranch(request.defaultBranch() != null && !request.defaultBranch().isBlank()
                ? request.defaultBranch().trim() : "main");
        component.setOwnerTeamId(request.ownerTeamId());
        component.setSystem(resolveSystem(request.systemId()));
        replace(component.getTags(), request.tags(), true);
        replace(component.getTechStack(), request.techStack(), false);
    }

    private static void replace(Set<String> target, Set<String> source, boolean lowercase) {
        target.clear();
        if (source != null) {
            source.stream().map(String::trim).filter(s -> !s.isEmpty())
                    .map(s -> lowercase ? s.toLowerCase(Locale.ROOT) : s).forEach(target::add);
        }
    }

    private CatalogSystem resolveSystem(Long systemId) {
        if (systemId == null) {
            return null;
        }
        return systems.findById(systemId)
                .orElseThrow(() -> DevOpsHubException.notFound("System not found with id " + systemId));
    }

    private void assertEditable(Component component) {
        if (component.isArchived()) {
            throw DevOpsHubException.unprocessable("COMPONENT_ARCHIVED",
                    "Component is archived. Restore it (status ACTIVE) before editing.");
        }
    }

    Component find(Long id) {
        return components.findById(id)
                .orElseThrow(() -> DevOpsHubException.notFound("Component not found with id " + id));
    }

    static AuthenticatedUser caller() {
        return CurrentUser.require();
    }
}
