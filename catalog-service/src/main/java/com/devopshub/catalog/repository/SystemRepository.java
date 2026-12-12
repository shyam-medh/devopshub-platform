package com.devopshub.catalog.repository;

import com.devopshub.catalog.entity.CatalogSystem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemRepository extends JpaRepository<CatalogSystem, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsBySlug(String slug);
}
