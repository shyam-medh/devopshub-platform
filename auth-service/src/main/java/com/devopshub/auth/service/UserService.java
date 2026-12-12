package com.devopshub.auth.service;

import com.devopshub.auth.dto.UserResponse;
import com.devopshub.auth.entity.Role;
import com.devopshub.auth.entity.User;
import com.devopshub.auth.repository.RefreshTokenRepository;
import com.devopshub.auth.repository.UserRepository;
import com.devopshub.common.error.DevOpsHubException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UserService {

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;

    public UserService(UserRepository users, RefreshTokenRepository refreshTokens) {
        this.users = users;
        this.refreshTokens = refreshTokens;
    }

    @Transactional(readOnly = true)
    public Page<User> list(Pageable pageable) {
        return users.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return UserResponse.from(find(id));
    }

    public UserResponse changeRole(Long id, Role role) {
        User user = find(id);
        if (user.getRole() == Role.ADMIN && role != Role.ADMIN) {
            assertNotLastAdmin(user);
        }
        user.setRole(role);
        return UserResponse.from(users.save(user));
    }

    public UserResponse setEnabled(Long id, boolean enabled) {
        User user = find(id);
        if (!enabled) {
            if (user.getRole() == Role.ADMIN && user.isEnabled()) {
                assertNotLastAdmin(user);
            }
            refreshTokens.revokeAllForUser(user.getId());
        }
        user.setEnabled(enabled);
        return UserResponse.from(users.save(user));
    }

    private void assertNotLastAdmin(User user) {
        if (user.isEnabled() && users.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
            throw DevOpsHubException.unprocessable("LAST_ADMIN", "At least one enabled ADMIN must remain");
        }
    }

    private User find(Long id) {
        return users.findById(id).orElseThrow(() -> DevOpsHubException.notFound("User not found with id " + id));
    }
}
