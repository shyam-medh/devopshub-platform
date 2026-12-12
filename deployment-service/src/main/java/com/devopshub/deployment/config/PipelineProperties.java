package com.devopshub.deployment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "devopshub.pipeline")
public record PipelineProperties(boolean enabled, long stepDelayMs) {

    public PipelineProperties {
        stepDelayMs = stepDelayMs >= 0 ? stepDelayMs : 3000;
    }
}
