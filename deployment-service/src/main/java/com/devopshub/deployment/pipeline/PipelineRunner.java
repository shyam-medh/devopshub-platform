package com.devopshub.deployment.pipeline;

import com.devopshub.common.error.DevOpsHubException;
import com.devopshub.deployment.config.PipelineProperties;
import com.devopshub.deployment.entity.Deployment;
import com.devopshub.deployment.entity.DeploymentStatus;
import com.devopshub.deployment.repository.DeploymentRepository;
import com.devopshub.deployment.service.DeploymentLifecycle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * Simulated release pipeline: moves a deployment PENDING -> IN_PROGRESS -> SUCCEEDED/FAILED, writing log lines.
 * A version label containing "fail" deliberately fails (handy for demos and tests). The run stops quietly
 * if the deployment is cancelled in the meantime. Replace the body with a real CI/CD integration later.
 */
@Component
public class PipelineRunner {

    private static final Logger log = LoggerFactory.getLogger(PipelineRunner.class);
    private static final String ACTOR = "pipeline";
    private static final List<String> STAGES = List.of("Building artifact", "Running smoke tests", "Rolling out to environment");

    private final DeploymentLifecycle lifecycle;
    private final DeploymentRepository deployments;
    private final PipelineProperties props;

    public PipelineRunner(DeploymentLifecycle lifecycle, DeploymentRepository deployments, PipelineProperties props) {
        this.lifecycle = lifecycle;
        this.deployments = deployments;
        this.props = props;
    }

    @Async("pipelineExecutor")
    public void run(Long deploymentId) {
        if (!props.enabled()) {
            return;
        }
        try {
            pause();
            if (!advance(deploymentId, DeploymentStatus.IN_PROGRESS, "Pipeline started")) {
                return;
            }
            for (String stage : STAGES) {
                pause();
                if (lifecycle.statusOf(deploymentId) != DeploymentStatus.IN_PROGRESS) {
                    return;
                }
                lifecycle.log(deploymentId, stage, ACTOR);
            }
            pause();
            Deployment d = deployments.findById(deploymentId).orElse(null);
            if (d == null) {
                return;
            }
            if (d.getVersionLabel().toLowerCase(Locale.ROOT).contains("fail")) {
                advance(deploymentId, DeploymentStatus.FAILED, "Simulated failure: health check did not pass after rollout");
            } else {
                advance(deploymentId, DeploymentStatus.SUCCEEDED, "Deployment succeeded; health check passed");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Pipeline for deployment {} interrupted", deploymentId);
        } catch (RuntimeException ex) {
            log.error("Pipeline for deployment {} crashed", deploymentId, ex);
            advance(deploymentId, DeploymentStatus.FAILED, "Pipeline error: " + ex.getClass().getSimpleName());
        }
    }

    /** Returns false when the move is no longer possible (e.g. the deployment was cancelled meanwhile). */
    private boolean advance(Long id, DeploymentStatus to, String message) {
        try {
            lifecycle.transition(id, to, message, ACTOR);
            return true;
        } catch (DevOpsHubException | OptimisticLockingFailureException ex) {
            log.info("Pipeline could not move deployment {} to {}: {}", id, to, ex.getMessage());
            return false;
        }
    }

    private void pause() throws InterruptedException {
        if (props.stepDelayMs() > 0) {
            Thread.sleep(props.stepDelayMs());
        }
    }
}
