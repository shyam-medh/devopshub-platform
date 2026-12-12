package com.devopshub.catalog.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SlugsTest {

    @Test
    void turnsNamesIntoUrlSafeSlugs() {
        assertThat(Slugs.from("Payment Gateway Service")).isEqualTo("payment-gateway-service");
        assertThat(Slugs.from("  Café -- API v2!  ")).isEqualTo("cafe-api-v2");
        assertThat(Slugs.from("!!!")).isEmpty();
    }

    @Test
    void neverExceedsTheColumnLength() {
        assertThat(Slugs.from("a".repeat(250))).hasSize(100);
    }
}
