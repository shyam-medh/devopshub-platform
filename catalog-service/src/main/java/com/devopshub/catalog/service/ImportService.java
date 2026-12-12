package com.devopshub.catalog.service;

import com.devopshub.catalog.dto.ComponentRequest;
import com.devopshub.catalog.dto.ComponentResponse;
import com.devopshub.catalog.dto.ImportRequest;
import com.devopshub.catalog.dto.ImportResponse;
import com.devopshub.catalog.entity.Component;
import com.devopshub.catalog.importer.CatalogInfo;
import com.devopshub.catalog.importer.CatalogInfoFetcher;
import com.devopshub.catalog.importer.CatalogInfoParser;
import com.devopshub.catalog.repository.ComponentRepository;
import com.devopshub.common.error.DevOpsHubException;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Registers a component from the catalog-info.yaml found in its GitHub repository. */
@Service
@org.springframework.transaction.annotation.Transactional
public class ImportService {

    private final CatalogInfoFetcher fetcher;
    private final CatalogInfoParser parser;
    private final ComponentService componentService;
    private final ComponentRepository components;

    public ImportService(CatalogInfoFetcher fetcher, CatalogInfoParser parser,
                         ComponentService componentService, ComponentRepository components) {
        this.fetcher = fetcher;
        this.parser = parser;
        this.componentService = componentService;
        this.components = components;
    }

    public ImportResponse importFromGitHub(ImportRequest request) {
        // authorise before making any outbound call
        CatalogAccess.requireManage(request.ownerTeamId());

        String repoUrl = request.repoUrl().replaceAll("/+$", "");
        String[] parts = repoUrl.substring("https://github.com/".length()).split("/");
        String branch = request.branch() == null || request.branch().isBlank() ? "main" : request.branch().trim();
        if (!branch.matches("^[A-Za-z0-9._/-]{1,100}$")) {
            throw DevOpsHubException.badRequest("INVALID_BRANCH", "Invalid branch name");
        }
        URI raw = URI.create("https://raw.githubusercontent.com/" + parts[0] + "/" + parts[1] + "/" + branch + "/catalog-info.yaml");

        CatalogInfo info = parser.parse(fetcher.fetch(raw));

        ComponentRequest create = new ComponentRequest(
                info.name(), null, info.description(), info.kind(), info.lifecycle(), repoUrl, branch,
                new HashSet<>(info.techStack()), new HashSet<>(info.tags()),
                request.ownerTeamId(), request.systemId(), null);
        ComponentResponse created = componentService.create(create);

        List<String> unresolved = new ArrayList<>();
        Set<Long> dependencyIds = new HashSet<>();
        for (String slug : info.dependsOn()) {
            components.findBySlug(slug).map(Component::getId).ifPresentOrElse(dependencyIds::add, () -> unresolved.add(slug));
        }
        if (!dependencyIds.isEmpty()) {
            componentService.setDependencies(created.id(), dependencyIds);
        }
        return new ImportResponse(componentService.get(created.id()), unresolved);
    }
}
