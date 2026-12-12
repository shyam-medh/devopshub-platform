package com.devopshub.deployment.repository;

import com.devopshub.deployment.entity.DeploymentEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeploymentEventRepository extends JpaRepository<DeploymentEvent, Long> {

    List<DeploymentEvent> findByDeploymentIdOrderByIdAsc(Long deploymentId);
}
