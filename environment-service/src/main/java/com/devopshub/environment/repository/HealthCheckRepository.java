package com.devopshub.environment.repository;

import com.devopshub.environment.entity.HealthCheck;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface HealthCheckRepository extends JpaRepository<HealthCheck, Long> {

    List<HealthCheck> findByEnvironmentIdOrderByCheckedAtDesc(Long environmentId, Pageable pageable);

    @Modifying
    @Query("delete from HealthCheck h where h.checkedAt < :cutoff")
    int deleteOlderThan(Instant cutoff);
}
