package com.devopshub.catalog.entity;

import com.devopshub.common.persistence.BaseEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.HashSet;
import java.util.Set;

/** A registered piece of software: service, library, website or data pipeline. */
@Entity
@Table(name = "components")
public class Component extends BaseEntity {

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 100)
    private String slug;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ComponentKind kind = ComponentKind.SERVICE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Lifecycle lifecycle = Lifecycle.EXPERIMENTAL;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ComponentStatus status = ComponentStatus.ACTIVE;

    @Column(name = "git_repo_url", nullable = false)
    private String gitRepoUrl;

    @Column(name = "default_branch", nullable = false, length = 100)
    private String defaultBranch = "main";

    @Column(name = "owner_team_id")
    private Long ownerTeamId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "system_id")
    private CatalogSystem system;

    @Column(name = "created_by", nullable = false, length = 50)
    private String createdBy;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "component_tags", joinColumns = @JoinColumn(name = "component_id"))
    @Column(name = "tag", length = 30)
    private Set<String> tags = new HashSet<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "component_tech_stack", joinColumns = @JoinColumn(name = "component_id"))
    @Column(name = "tech", length = 50)
    private Set<String> techStack = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "component_dependencies",
            joinColumns = @JoinColumn(name = "component_id"),
            inverseJoinColumns = @JoinColumn(name = "depends_on_id"))
    private Set<Component> dependencies = new HashSet<>();

    protected Component() {
    }

    public Component(String name, String slug, String createdBy) {
        this.name = name;
        this.slug = slug;
        this.createdBy = createdBy;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSlug() { return slug; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public ComponentKind getKind() { return kind; }
    public void setKind(ComponentKind kind) { this.kind = kind; }
    public Lifecycle getLifecycle() { return lifecycle; }
    public void setLifecycle(Lifecycle lifecycle) { this.lifecycle = lifecycle; }
    public ComponentStatus getStatus() { return status; }
    public void setStatus(ComponentStatus status) { this.status = status; }
    public String getGitRepoUrl() { return gitRepoUrl; }
    public void setGitRepoUrl(String gitRepoUrl) { this.gitRepoUrl = gitRepoUrl; }
    public String getDefaultBranch() { return defaultBranch; }
    public void setDefaultBranch(String defaultBranch) { this.defaultBranch = defaultBranch; }
    public Long getOwnerTeamId() { return ownerTeamId; }
    public void setOwnerTeamId(Long ownerTeamId) { this.ownerTeamId = ownerTeamId; }
    public CatalogSystem getSystem() { return system; }
    public void setSystem(CatalogSystem system) { this.system = system; }
    public String getCreatedBy() { return createdBy; }
    public Set<String> getTags() { return tags; }
    public Set<String> getTechStack() { return techStack; }
    public Set<Component> getDependencies() { return dependencies; }

    public boolean isArchived() {
        return status == ComponentStatus.ARCHIVED;
    }
}
