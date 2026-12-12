package com.devopshub.common.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-that-is-at-least-32-bytes-long";

    private JwtService service(String secret, String issuer, long minutes) {
        JwtProperties props = new JwtProperties();
        props.setSecret(secret);
        props.setIssuer(issuer);
        props.setAccessTokenMinutes(minutes);
        return new JwtService(props);
    }

    @Test
    void roundTripPreservesIdentityAndTeams() {
        JwtService jwt = service(SECRET, "iss", 15);
        AuthenticatedUser user = new AuthenticatedUser(7L, "alice", "USER", List.of(1L, 2L), List.of(2L));

        AuthenticatedUser parsed = jwt.parse(jwt.generateAccessToken(user)).orElseThrow();

        assertThat(parsed).isEqualTo(user);
        assertThat(parsed.isMaintainerOf(2L)).isTrue();
        assertThat(parsed.isMaintainerOf(1L)).isFalse();
        assertThat(parsed.isMemberOf(1L)).isTrue();
    }

    @Test
    void rejectsTamperedToken() {
        JwtService jwt = service(SECRET, "iss", 15);
        String token = jwt.generateAccessToken(new AuthenticatedUser(1L, "bob", "ADMIN", List.of(), List.of()));

        assertThat(jwt.parse(token + "x")).isEmpty();
        assertThat(jwt.parse("not-a-jwt")).isEmpty();
    }

    @Test
    void rejectsTokenSignedWithDifferentSecretOrIssuer() {
        AuthenticatedUser user = new AuthenticatedUser(1L, "bob", "USER", List.of(), List.of());
        String token = service(SECRET, "iss", 15).generateAccessToken(user);

        assertThat(service("another-secret-that-is-also-32-bytes-long!!", "iss", 15).parse(token)).isEmpty();
        assertThat(service(SECRET, "other-issuer", 15).parse(token)).isEmpty();
    }

    @Test
    void rejectsExpiredToken() {
        JwtService jwt = service(SECRET, "iss", -1);
        String token = jwt.generateAccessToken(new AuthenticatedUser(1L, "bob", "USER", List.of(), List.of()));

        assertThat(jwt.parse(token)).isEmpty();
    }

    @Test
    void failsFastOnWeakOrMissingSecret() {
        assertThatThrownBy(() -> service("short", "iss", 15)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service(null, "iss", 15)).isInstanceOf(IllegalStateException.class);
    }
}
