package com.devopshub.auth.dto;

import com.devopshub.auth.entity.Team;

import java.time.Instant;

public record TeamResponse(Long id, String name, String description, long memberCount, Instant createdAt) {

    public static TeamResponse from(Team t, long memberCount) {
        return new TeamResponse(t.getId(), t.getName(), t.getDescription(), memberCount, t.getCreatedAt());
    }
}
