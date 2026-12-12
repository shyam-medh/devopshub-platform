package com.devopshub.auth.repository;

import com.devopshub.auth.entity.Role;
import com.devopshub.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    long countByRoleAndEnabledTrue(Role role);
}
