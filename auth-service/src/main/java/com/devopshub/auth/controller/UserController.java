package com.devopshub.auth.controller;

import com.devopshub.auth.dto.EnabledUpdateRequest;
import com.devopshub.auth.dto.RoleUpdateRequest;
import com.devopshub.auth.dto.UserResponse;
import com.devopshub.auth.service.UserService;
import com.devopshub.common.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Users (admin)")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "List users (paged)")
    public PageResponse<UserResponse> list(@PageableDefault(size = 20, sort = "username") Pageable pageable) {
        return PageResponse.of(userService.list(pageable), UserResponse::from);
    }

    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id) {
        return userService.get(id);
    }

    @PatchMapping("/{id}/role")
    @Operation(summary = "Change a user's global role")
    public UserResponse changeRole(@PathVariable Long id, @Valid @RequestBody RoleUpdateRequest request) {
        return userService.changeRole(id, request.role());
    }

    @PatchMapping("/{id}/enabled")
    @Operation(summary = "Enable or disable a user (disabling revokes refresh tokens)")
    public UserResponse setEnabled(@PathVariable Long id, @Valid @RequestBody EnabledUpdateRequest request) {
        return userService.setEnabled(id, request.enabled());
    }
}
