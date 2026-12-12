package com.devopshub.environment.service;

import com.devopshub.environment.config.HealthProperties;
import com.devopshub.environment.entity.Environment;
import com.devopshub.environment.probe.HealthProbe;
import com.devopshub.environment.probe.ProbeResult;
import com.devopshub.environment.repository.EnvironmentRepository;
import com.devopshub.environment.repository.HealthCheckRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@Service
public class HealthCheckService {

    private static final Logger log = LoggerFactory.getLogger(HealthCheckService.class);

    private final EnvironmentRepository environments;
    private final HealthCheckRepository history;
    private final HealthProbe probe;
    private final HealthRecorder recorder;
    private final HealthProperties props;
    private final Clock clock;
    private final ExecutorService executor;

    public HealthCheckService(EnvironmentRepository environments, HealthCheckRepository history, HealthProbe probe,
                              HealthRecorder recorder, HealthProperties props, Clock clock) {
        this.environments = environments;
        this.history = history;
        this.probe = probe;
        this.recorder = recorder;
        this.props = props;
        this.clock = clock;
        this.executor = Executors.newFixedThreadPool(props.parallelism(), r -> {
            Thread t = new Thread(r, "health-probe");
            t.setDaemon(true);
            return t;
        });
    }

    /** Probes one environment now. Not transactional: the HTTP call must never hold a DB connection. */
    public Optional<Environment> check(Long environmentId, String source) {
        return environments.findById(environmentId).flatMap(env -> {
            ProbeResult result = probe.probe(env.getServerUrl(), env.getHealthCheckPath());
            return recorder.record(environmentId, result, source);
        });
    }

    /** Probes every environment in parallel; one slow or failing target never blocks the others. */
    public int checkAll() {
        List<Long> ids = environments.findAllIds();
        long budgetMs = props.timeoutMs() * 2 + 2_000L;
        List<CompletableFuture<Void>> futures = ids.stream()
                .map(id -> CompletableFuture.runAsync(() -> safeCheck(id), executor)
                        .orTimeout(budgetMs * Math.max(1, ids.size() / props.parallelism() + 1), TimeUnit.MILLISECONDS)
                        .exceptionally(ex -> {
                            log.warn("Health probe for environment {} did not finish: {}", id, ex.getMessage());
                            return null;
                        }))
                .toList();
        futures.forEach(CompletableFuture::join);
        return ids.size();
    }

    @Transactional
    public int purgeOldHistory() {
        return history.deleteOlderThan(Instant.now(clock).minus(Duration.ofDays(props.retentionDays())));
    }

    private void safeCheck(Long id) {
        try {
            check(id, "SCHEDULED");
        } catch (RuntimeException ex) {
            log.error("Health check for environment {} failed unexpectedly", id, ex);
        }
    }
}
