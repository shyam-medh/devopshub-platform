package com.devopshub.catalog.repository;

import com.devopshub.catalog.entity.Component;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ComponentRepository extends JpaRepository<Component, Long>, JpaSpecificationExecutor<Component> {

    Optional<Component> findBySlug(String slug);

    boolean existsByNameIgnoreCase(String name);

    boolean existsBySlug(String slug);

    long countBySystemId(Long systemId);

    /** Ids of the components that {@code id} directly depends on. */
    @Query("select d.id from Component c join c.dependencies d where c.id = :id")
    List<Long> findDependencyIds(Long id);

    /** Components that directly depend on {@code id}. */
    @Query("select c from Component c join c.dependencies d where d.id = :id order by c.name")
    List<Component> findDependents(Long id);

    @Query("select d from Component c join c.dependencies d where c.id = :id order by d.name")
    List<Component> findDependencies(Long id);

    List<Component> findAllByIdIn(Collection<Long> ids);
}
