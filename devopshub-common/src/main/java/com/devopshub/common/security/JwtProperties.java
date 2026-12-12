package com.devopshub.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code devopshub.jwt.*} settings. The secret must be supplied through the environment
 * (at least 32 bytes) - there is deliberately no built-in default outside the local profile.
 */
@ConfigurationProperties(prefix = "devopshub.jwt")
public class JwtProperties {

    private String secret;
    private String issuer = "devopshub-auth";
    private long accessTokenMinutes = 15;

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public long getAccessTokenMinutes() {
        return accessTokenMinutes;
    }

    public void setAccessTokenMinutes(long accessTokenMinutes) {
        this.accessTokenMinutes = accessTokenMinutes;
    }
}
