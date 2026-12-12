package com.devopshub.auth.config;

import com.devopshub.auth.entity.Role;
import com.devopshub.auth.entity.User;
import com.devopshub.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first ADMIN from environment variables if no admin exists yet.
 */
@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final AdminProperties props;
    private final UserRepository users;
    private final PasswordEncoder encoder;

    public AdminSeeder(AdminProperties props, UserRepository users, PasswordEncoder encoder) {
        this.props = props;
        this.users = users;
        this.encoder = encoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (isBlank(props.username()) || isBlank(props.password())) {
            log.info("No ADMIN_USERNAME/ADMIN_PASSWORD configured - skipping admin seeding");
            return;
        }
        if (users.countByRoleAndEnabledTrue(Role.ADMIN) > 0) {
            return;
        }
        String username = props.username().trim().toLowerCase();
        if (users.existsByUsername(username)) {
            log.warn("Cannot seed admin: username '{}' already exists as a non-admin", username);
            return;
        }
        String email = isBlank(props.email()) ? username + "@devopshub.local" : props.email().trim().toLowerCase();
        users.save(new User(username, email, encoder.encode(props.password()), Role.ADMIN));
        log.info("Seeded initial ADMIN account '{}'", username);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
