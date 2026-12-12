package com.devopshub.auth.service;

import com.devopshub.auth.config.AuthProperties;
import com.devopshub.auth.dto.LoginRequest;
import com.devopshub.auth.dto.MeResponse;
import com.devopshub.auth.dto.MembershipResponse;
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
import com.devopshub.common.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class AuthService {

    private static final String INVALID_CREDENTIALS = "Invalid username or password";

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final TeamMembershipRepository memberships;
    private final TokenService tokenService;
    private final PasswordEncoder encoder;
    private final AuthProperties props;
    private final Clock clock;
    /** Valid BCrypt hash used to keep response time similar when the username does not exist. */
    private final String dummyHash;

    public AuthService(UserRepository users, RefreshTokenRepository refreshTokens, TeamMembershipRepository memberships,
                       TokenService tokenService, PasswordEncoder encoder, AuthProperties props, Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.memberships = memberships;
        this.tokenService = tokenService;
        this.encoder = encoder;
        this.props = props;
        this.clock = clock;
        this.dummyHash = encoder.encode("timing-equalizer");
    }

    /** Self-registration always creates a plain USER. Elevation is an ADMIN-only operation. */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        String username = request.username().trim().toLowerCase();
        String email = request.email().trim().toLowerCase();
        if (users.existsByUsername(username)) {
            throw DevOpsHubException.conflict("USERNAME_TAKEN", "Username '" + username + "' is already taken");
        }
        if (users.existsByEmail(email)) {
            throw DevOpsHubException.conflict("EMAIL_TAKEN", "Email is already registered");
        }
        User saved = users.save(new User(username, email, encoder.encode(request.password()), Role.USER));
        return UserResponse.from(saved);
    }

    /** Failed attempts must persist even though we throw, hence noRollbackFor. */
    @Transactional(noRollbackFor = DevOpsHubException.class)
    public TokenResponse login(LoginRequest request) {
        Instant now = Instant.now(clock);
        User user = users.findByUsername(request.username().trim().toLowerCase()).orElse(null);
        if (user == null) {
            encoder.matches(request.password(), dummyHash);
            throw DevOpsHubException.unauthorized(INVALID_CREDENTIALS);
        }
        if (user.isLocked(now)) {
            throw new DevOpsHubException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                    "Account temporarily locked after too many failed attempts. Try again later.");
        }
        if (!encoder.matches(request.password(), user.getPasswordHash())) {
            registerFailure(user, now);
            throw DevOpsHubException.unauthorized(INVALID_CREDENTIALS);
        }
        if (!user.isEnabled()) {
            throw DevOpsHubException.forbidden("Account is disabled");
        }
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        return tokenService.issue(user);
    }

    /** Rotates the refresh token. Re-use of an already revoked token revokes every session of that user. */
    @Transactional(noRollbackFor = DevOpsHubException.class)
    public TokenResponse refresh(RefreshRequest request) {
        RefreshToken token = refreshTokens.findByTokenHashWithUser(TokenService.hash(request.refreshToken()))
                .orElseThrow(() -> DevOpsHubException.unauthorized("Invalid refresh token"));
        Instant now = Instant.now(clock);
        if (token.isRevoked()) {
            refreshTokens.revokeAllForUser(token.getUser().getId());
            throw DevOpsHubException.unauthorized("Refresh token has been revoked");
        }
        if (!token.isUsable(now)) {
            throw DevOpsHubException.unauthorized("Refresh token has expired");
        }
        User user = token.getUser();
        if (!user.isEnabled()) {
            throw DevOpsHubException.forbidden("Account is disabled");
        }
        token.revoke();
        return tokenService.issue(user);
    }

    @Transactional
    public void logout(RefreshRequest request) {
        refreshTokens.findByTokenHashWithUser(TokenService.hash(request.refreshToken()))
                .ifPresent(RefreshToken::revoke);
    }

    @Transactional(readOnly = true)
    public MeResponse me() {
        Long id = CurrentUser.require().id();
        User user = users.findById(id).orElseThrow(() -> DevOpsHubException.unauthorized("User no longer exists"));
        List<MembershipResponse> teams = memberships.findByUserIdWithTeam(id).stream()
                .map(MembershipResponse::from).toList();
        return new MeResponse(UserResponse.from(user), teams);
    }

    private void registerFailure(User user, Instant now) {
        int attempts = user.getFailedLoginAttempts() + 1;
        if (attempts >= props.maxFailedLogins()) {
            user.setLockedUntil(now.plus(Duration.ofMinutes(props.lockMinutes())));
            attempts = 0;
        }
        user.setFailedLoginAttempts(attempts);
    }
}
