package com.devopshub.catalog.entity;

import com.devopshub.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** A group of components that together deliver a capability (Backstage "System"). */
@Entity
@Table(name = "systems")
public class CatalogSystem extends BaseEntity {

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 100)
    private String slug;

    @Column(length = 500)
    private String description;

    @Column(name = "owner_team_id")
    private Long ownerTeamId;

    protected CatalogSystem() {
    }

    public CatalogSystem(String name, String slug, String description, Long ownerTeamId) {
        this.name = name;
        this.slug = slug;
        this.description = description;
        this.ownerTeamId = ownerTeamId;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSlug() { return slug; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Long getOwnerTeamId() { return ownerTeamId; }
    public void setOwnerTeamId(Long ownerTeamId) { this.ownerTeamId = ownerTeamId; }
}
