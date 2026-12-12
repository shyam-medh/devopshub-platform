package com.devopshub.environment.repository;

import com.devopshub.environment.entity.Environment;
import com.devopshub.environment.entity.EnvironmentStatus;
import com.devopshub.environment.entity.EnvironmentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface EnvironmentRepository extends JpaRepository<Environment, Long> {

    List<Environment> findByComponentIdOrderByType(Long componentId);

    boolean existsByComponentIdAndType(Long componentId, EnvironmentType type);

    @Query("""
            select e from Environment e
            where (:status is null or e.status = :status)
              and (:type is null or e.type = :type)
              and (:componentId is null or e.componentId = :componentId)
            """)
    Page<Environment> search(EnvironmentStatus status, EnvironmentType type, Long componentId, Pageable pageable);

    @Query("select e.id from Environment e")
    List<Long> findAllIds();
}
