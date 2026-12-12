package com.devopshub.environment.probe;

import com.devopshub.common.error.DevOpsHubException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlGuardTest {

    @Test
    void acceptsHttpAndHttpsIncludingLoopback() {
        assertThat(UrlGuard.validate("https://example.com/app")).isNotNull();
        assertThat(UrlGuard.validate("http://localhost:8080")).isNotNull();
        assertThat(UrlGuard.validate("http://does-not-resolve.invalid")).isNotNull();
    }

    @Test
    void rejectsOtherSchemesCredentialsAndMetadataAddresses() {
        assertThatThrownBy(() -> UrlGuard.validate("ftp://example.com")).isInstanceOf(DevOpsHubException.class);
        assertThatThrownBy(() -> UrlGuard.validate("file:///etc/passwd")).isInstanceOf(DevOpsHubException.class);
        assertThatThrownBy(() -> UrlGuard.validate("http://user:pw@example.com")).isInstanceOf(DevOpsHubException.class);
        assertThatThrownBy(() -> UrlGuard.validate("http://169.254.169.254/latest/meta-data")).isInstanceOf(DevOpsHubException.class);
        assertThatThrownBy(() -> UrlGuard.validate("http://0.0.0.0:80")).isInstanceOf(DevOpsHubException.class);
        assertThatThrownBy(() -> UrlGuard.validate("not a url")).isInstanceOf(DevOpsHubException.class);
    }
}
