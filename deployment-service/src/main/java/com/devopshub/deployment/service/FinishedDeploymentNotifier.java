package com.devopshub.deployment.service;

import com.devopshub.deployment.client.Notifier;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** After the status change is committed, tell the person who triggered the deployment. Never blocks or fails it. */
@Component
public class FinishedDeploymentNotifier {

    private final Notifier notifier;

    public FinishedDeploymentNotifier(Notifier notifier) {
        this.notifier = notifier;
    }

    @Async("pipelineExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(DeploymentFinishedEvent event) {
        String title = "Deployment #" + event.deploymentId() + " " + event.status();
        String message = "Version " + event.versionLabel() + " of component " + event.componentId() + " on "
                + event.environmentType() + " finished with status " + event.status() + ".";
        String link = "/components/" + event.componentId() + "/deployments/" + event.deploymentId();
        notifier.notifyUser(event.triggeredByUserId(), event.triggeredByUsername(), title, message, link);
    }
}
