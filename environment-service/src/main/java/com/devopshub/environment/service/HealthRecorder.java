package com.devopshub.environment.service;

import com.devopshub.environment.entity.Environment;
import com.devopshub.environment.entity.EnvironmentStatus;
import com.devopshub.environment.entity.HealthCheck;
import com.devopshub.environment.probe.ProbeResult;
import com.devopshub.environment.repository.EnvironmentRepository;
import com.devopshub.environment.repository.HealthCheckRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/** Persists a probe result in one short transaction (kept separate so no DB transaction spans an HTTP call). */
@Component
public class HealthRecorder {

    private final EnvironmentRepository environments;
    private final HealthCheckRepository history;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public HealthRecorder(EnvironmentRepository environments, HealthCheckRepository history,
                          ApplicationEventPublisher events, Clock clock) {
        this.environments = environments;
        this.history = history;
        this.events = events;
        this.clock = clock;
    }

    /** Returns the updated environment, or empty if it was deleted while the probe was running. */
    @Transactional
    public Optional<Environment> record(Long environmentId, ProbeResult result, String source) {
        return environments.findById(environmentId).map(env -> {
            Instant now = Instant.now(clock);
            EnvironmentStatus before = env.getStatus();
            boolean changed = env.applyStatus(result.status(), now, result.responseMs());
            environments.save(env);
            history.save(new HealthCheck(environmentId, result.status(), result.responseMs(),
                    result.httpStatus(), result.message(), source, now));
            if (changed) {
                events.publishEvent(new EnvironmentStatusChangedEvent(
                        environmentId, env.getComponentId(), env.getType(), before, result.status()));
            }
            return env;
        });
    }
}
