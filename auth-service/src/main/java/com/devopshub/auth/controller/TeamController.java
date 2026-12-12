package com.devopshub.auth.controller;

import com.devopshub.auth.dto.MemberRequest;
import com.devopshub.auth.dto.MemberResponse;
import com.devopshub.auth.dto.MemberRoleRequest;
import com.devopshub.auth.dto.TeamDetailResponse;
import com.devopshub.auth.dto.TeamRequest;
import com.devopshub.auth.dto.TeamResponse;
import com.devopshub.auth.service.TeamService;
import com.devopshub.common.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/teams")
@Tag(name = "Teams")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @GetMapping
    public PageResponse<TeamResponse> list(@PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return PageResponse.of(teamService.list(pageable), t -> t);
    }

    @GetMapping("/{id}")
    public TeamDetailResponse get(@PathVariable Long id) {
        return teamService.get(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a team (ADMIN)")
    public ResponseEntity<TeamResponse> create(@Valid @RequestBody TeamRequest request) {
        TeamResponse created = teamService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public TeamResponse update(@PathVariable Long id, @Valid @RequestBody TeamRequest request) {
        return teamService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        teamService.delete(id);
    }

    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a member (ADMIN or team maintainer)")
    public MemberResponse addMember(@PathVariable Long id, @Valid @RequestBody MemberRequest request) {
        return teamService.addMember(id, request);
    }

    @PutMapping("/{id}/members/{userId}")
    @Operation(summary = "Change a member's team role (ADMIN or team maintainer)")
    public MemberResponse changeMemberRole(@PathVariable Long id, @PathVariable Long userId,
                                           @Valid @RequestBody MemberRoleRequest request) {
        return teamService.changeMemberRole(id, userId, request.role());
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a member (ADMIN or team maintainer)")
    public void removeMember(@PathVariable Long id, @PathVariable Long userId) {
        teamService.removeMember(id, userId);
    }
}
