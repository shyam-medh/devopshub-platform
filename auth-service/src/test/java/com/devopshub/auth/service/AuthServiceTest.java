package com.devopshub.auth.service;

import com.devopshub.auth.config.AuthProperties;
import com.devopshub.auth.dto.LoginRequest;
import com.devopshub.auth.dto.RefreshRequest;
import com.devopshub.auth.dto.RegisterRequest;
import com.devopshub.auth.dto.TokenResponse;
import com.devopshub.auth.dto.UserResponse;
import com.devopshub.auth.entity.RefreshToken;
import com.devopshub.auth.entity.Role;
import com.devopshub.auth.entity.User;
import com.devopshub.auth.repository.RefreshTokenRepository;
import com.devopshub.auth.repository.TeamMembershipRepository;
import com.devopshub.auth.repository.UserRepository;
import com.devopshub.common.error.DevOpsHubException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock UserRepository users;
    @Mock RefreshTokenRepository refreshTokens;
    @Mock TeamMembershipRepository memberships;
    @Mock TokenService tokenService;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, refreshTokens, memberships, tokenService, encoder,
                new AuthProperties(7, 3, 15), clock);
    }

    private User user(String name, String rawPassword) {
        return new User(name, name + "@x.io", encoder.encode(rawPassword), Role.USER);
    }

    @Test
    void registerAlwaysCreatesPlainUserAndLowercasesNames() {
        when(users.existsByUsername("alice")).thenReturn(false);
        when(users.existsByEmail("alice@x.io")).thenReturn(false);
        when(users.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        UserResponse response = service.register(new RegisterRequest("Alice", "Alice@X.io", "Password1"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().getRole()).isEqualTo(Role.USER);
        assertThat(saved.getValue().getUsername()).isEqualTo("alice");
        assertThat(saved.getValue().getPasswordHash()).isNotEqualTo("Password1").startsWith("$2");
        assertThat(response.role()).isEqualTo(Role.USER);
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(users.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest("alice", "a@x.io", "Password1")))
                .isInstanceOf(DevOpsHubException.class)
                .extracting(e -> ((DevOpsHubException) e).getCode()).isEqualTo("USERNAME_TAKEN");
    }

    @Test
    void loginSucceedsAndResetsFailureCounter() {
        User u = user("alice", "Password1");
        u.setFailedLoginAttempts(2);
        when(users.findByUsername("alice")).thenReturn(Optional.of(u));
        TokenResponse tokens = new TokenResponse("a", "r", "Bearer", 900, UserResponse.from(u));
        when(tokenService.issue(u)).thenReturn(tokens);

        assertThat(service.login(new LoginRequest("Alice", "Password1"))).isSameAs(tokens);
        assertThat(u.getFailedLoginAttempts()).isZero();
    }

    @Test
    void loginUnknownUserIsUnauthorized() {
        when(users.findByUsername(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("ghost", "whatever1")))
                .isInstanceOfSatisfying(DevOpsHubException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void repeatedWrongPasswordsLockTheAccount() {
        User u = user("alice", "Password1");
        when(users.findByUsername("alice")).thenReturn(Optional.of(u));

        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> service.login(new LoginRequest("alice", "wrong-pass1")))
                    .isInstanceOfSatisfying(DevOpsHubException.class,
                            e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
        }

        assertThat(u.isLocked(NOW)).isTrue();
        assertThatThrownBy(() -> service.login(new LoginRequest("alice", "Password1")))
                .isInstanceOfSatisfying(DevOpsHubException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.LOCKED));
    }

    @Test
    void disabledAccountCannotLogin() {
        User u = user("alice", "Password1");
        u.setEnabled(false);
        when(users.findByUsername("alice")).thenReturn(Optional.of(u));

        assertThatThrownBy(() -> service.login(new LoginRequest("alice", "Password1")))
                .isInstanceOfSatisfying(DevOpsHubException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void refreshRotatesTheToken() {
        User u = user("alice", "Password1");
        RefreshToken stored = new RefreshToken(u, TokenService.hash("raw"), NOW.plusSeconds(60));
        when(refreshTokens.findByTokenHashWithUser(TokenService.hash("raw"))).thenReturn(Optional.of(stored));
        TokenResponse next = new TokenResponse("a2", "r2", "Bearer", 900, UserResponse.from(u));
        when(tokenService.issue(u)).thenReturn(next);

        assertThat(service.refresh(new RefreshRequest("raw"))).isSameAs(next);
        assertThat(stored.isRevoked()).isTrue();
    }

    @Test
    void reusingARevokedRefreshTokenRevokesAllSessions() {
        User u = user("alice", "Password1");
        RefreshToken stored = new RefreshToken(u, TokenService.hash("raw"), NOW.plusSeconds(60));
        stored.revoke();
        when(refreshTokens.findByTokenHashWithUser(TokenService.hash("raw"))).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.refresh(new RefreshRequest("raw"))).isInstanceOf(DevOpsHubException.class);
        verify(refreshTokens).revokeAllForUser(any());
    }

    @Test
    void expiredRefreshTokenIsRejected() {
        User u = user("alice", "Password1");
        RefreshToken stored = new RefreshToken(u, TokenService.hash("raw"), NOW.minusSeconds(1));
        when(refreshTokens.findByTokenHashWithUser(TokenService.hash("raw"))).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.refresh(new RefreshRequest("raw"))).isInstanceOf(DevOpsHubException.class);
    }
}
