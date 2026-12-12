package com.devopshub.environment.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class StatusChangeLogger {

    private static final Logger log = LoggerFactory.getLogger(StatusChangeLogger.class);

    @EventListener
    void on(EnvironmentStatusChangedEvent event) {
        log.info("Environment {} ({} of component {}) changed status {} -> {}", event.environmentId(),
                event.type(), event.componentId(), event.from(), event.to());
    }
}
