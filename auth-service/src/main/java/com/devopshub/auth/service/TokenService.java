package com.devopshub.auth.service;

import com.devopshub.auth.config.AuthProperties;
import com.devopshub.auth.dto.TokenResponse;
import com.devopshub.auth.dto.UserResponse;
import com.devopshub.auth.entity.RefreshToken;
import com.devopshub.auth.entity.TeamMembership;
import com.devopshub.auth.entity.TeamRole;
import com.devopshub.auth.entity.User;
import com.devopshub.auth.repository.RefreshTokenRepository;
import com.devopshub.auth.repository.TeamMembershipRepository;
import com.devopshub.common.security.AuthenticatedUser;
import com.devopshub.common.security.JwtService;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/**
 * Builds access tokens (identity + team claims) and manages opaque refresh tokens (stored as SHA-256 hashes).
 */
@Service
public class TokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JwtService jwtService;
    private final RefreshTokenRepository refreshTokens;
    private final TeamMembershipRepository memberships;
    private final AuthProperties props;
    private final Clock clock;

    public TokenService(JwtService jwtService, RefreshTokenRepository refreshTokens,
                        TeamMembershipRepository memberships, AuthProperties props, Clock clock) {
        this.jwtService = jwtService;
        this.refreshTokens = refreshTokens;
        this.memberships = memberships;
        this.props = props;
        this.clock = clock;
    }

    public TokenResponse issue(User user) {
        List<TeamMembership> teams = memberships.findByUserIdWithTeam(user.getId());
        List<Long> teamIds = teams.stream().map(m -> m.getTeam().getId()).toList();
        List<Long> maintainerIds = teams.stream()
                .filter(m -> m.getRole() == TeamRole.MAINTAINER).map(m -> m.getTeam().getId()).toList();
        AuthenticatedUser principal = new AuthenticatedUser(
                user.getId(), user.getUsername(), user.getRole().name(), teamIds, maintainerIds);

        String raw = newOpaqueToken();
        Instant expiresAt = Instant.now(clock).plus(Duration.ofDays(props.refreshTokenDays()));
        refreshTokens.save(new RefreshToken(user, hash(raw), expiresAt));

        return new TokenResponse(jwtService.generateAccessToken(principal), raw, "Bearer",
                jwtService.accessTokenSeconds(), UserResponse.from(user));
    }

    public static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String newOpaqueToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
