package com.devopshub.catalog.importer;

import com.devopshub.catalog.entity.ComponentKind;
import com.devopshub.catalog.entity.Lifecycle;
import com.devopshub.common.error.DevOpsHubException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CatalogInfoParserTest {

    private final CatalogInfoParser parser = new CatalogInfoParser();

    @Test
    void parsesAFullDescriptor() {
        CatalogInfo info = parser.parse("""
                apiVersion: devopshub/v1
                kind: Component
                metadata:
                  name: payments-api
                  description: Handles payments
                  tags: [payments, java]
                spec:
                  type: data-pipeline
                  lifecycle: production
                  techStack: [Spring Boot, PostgreSQL]
                  dependsOn: [auth-api]
                """);

        assertThat(info.name()).isEqualTo("payments-api");
        assertThat(info.kind()).isEqualTo(ComponentKind.DATA_PIPELINE);
        assertThat(info.lifecycle()).isEqualTo(Lifecycle.PRODUCTION);
        assertThat(info.tags()).containsExactly("payments", "java");
        assertThat(info.techStack()).containsExactly("Spring Boot", "PostgreSQL");
        assertThat(info.dependsOn()).containsExactly("auth-api");
    }

    @Test
    void appliesDefaultsForMinimalDescriptor() {
        CatalogInfo info = parser.parse("metadata:\n  name: tiny\n");

        assertThat(info.kind()).isEqualTo(ComponentKind.SERVICE);
        assertThat(info.lifecycle()).isEqualTo(Lifecycle.EXPERIMENTAL);
        assertThat(info.tags()).isEmpty();
    }

    @Test
    void rejectsMissingNameWrongKindAndGarbage() {
        assertThatThrownBy(() -> parser.parse("metadata: {}\n")).isInstanceOf(DevOpsHubException.class);
        assertThatThrownBy(() -> parser.parse("kind: API\nmetadata:\n  name: x\n")).isInstanceOf(DevOpsHubException.class);
        assertThatThrownBy(() -> parser.parse("- just\n- a list\n")).isInstanceOf(DevOpsHubException.class);
        assertThatThrownBy(() -> parser.parse("metadata:\n  name: x\nspec:\n  type: spaceship\n"))
                .isInstanceOf(DevOpsHubException.class);
    }

    @Test
    void doesNotInstantiateArbitraryClasses() {
        assertThatThrownBy(() -> parser.parse("!!java.net.URL [\"http://evil.example\"]"))
                .isInstanceOf(DevOpsHubException.class);
    }
}
