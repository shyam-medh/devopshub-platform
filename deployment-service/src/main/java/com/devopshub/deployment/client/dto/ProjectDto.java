package com.devopshub.deployment.client.dto;

/**
 * Data Transfer Object: Lightweight representation of a project record received from project-service.
 *
 * @param id Unique project identifier
 * @param name Project title
 * @param slug Machine-friendly project slug
 * @param gitRepoUrl Source code repository URL
 * @param defaultBranch Default target git branch (e.g. main)
 * @param status Operational lifecycle status (ACTIVE, ARCHIVED, DEPRECATED)
 */
public record ProjectDto(
    Long id,
    String name,
    String slug,
    String gitRepoUrl,
    String defaultBranch,
    String status
) {}

