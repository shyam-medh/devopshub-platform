package com.devopshub.deployment.repository;

import com.devopshub.deployment.entity.Deployment;
import com.devopshub.deployment.entity.DeploymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface DeploymentRepository extends JpaRepository<Deployment, Long> {

    @Query("""
            select d from Deployment d
            where d.componentId = :componentId
              and (:environmentId is null or d.environmentId = :environmentId)
              and (:status is null or d.status = :status)
            """)
    Page<Deployment> search(Long componentId, Long environmentId, DeploymentStatus status, Pageable pageable);

    boolean existsByEnvironmentIdAndStatusIn(Long environmentId, Collection<DeploymentStatus> statuses);

    /** Successful deployments of one environment, newest first (index 0 = what is running now). */
    List<Deployment> findByEnvironmentIdAndStatusOrderByCreatedAtDesc(Long environmentId, DeploymentStatus status);

    /** Newest successful deployment per environment of a component = "what is running where". */
    @Query("""
            select d from Deployment d
            where d.componentId = :componentId and d.status = com.devopshub.deployment.entity.DeploymentStatus.SUCCEEDED
              and d.id = (select max(x.id) from Deployment x
                          where x.environmentId = d.environmentId and x.status = com.devopshub.deployment.entity.DeploymentStatus.SUCCEEDED)
            order by d.environmentType
            """)
    List<Deployment> findCurrentByComponent(Long componentId);
}
