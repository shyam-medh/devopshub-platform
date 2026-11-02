package com.devopshub.deployment.client.dto;

/**
 * Data Transfer Object: Lightweight representation of an environment record received from environment-service.
 *
 * @param id Unique environment identifier
 * @param projectId Identifier of the owning project
 * @param name Environment display name (e.g. Staging, Production)
 * @param type Environment type category (DEVELOPMENT, STAGING, PRODUCTION, QA)
 * @param serverUrl Host URL or cluster endpoint
 * @param status Operational health status (HEALTHY, DEGRADED, DOWN, MAINTENANCE)
 */
public record EnvironmentDto(
    Long id,
    Long projectId,
    String name,
    String type,
    String serverUrl,
    String status
) {}

