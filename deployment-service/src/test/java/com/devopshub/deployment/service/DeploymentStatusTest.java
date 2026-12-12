package com.devopshub.deployment.service;

import com.devopshub.deployment.entity.DeploymentStatus;
import org.junit.jupiter.api.Test;

import static com.devopshub.deployment.entity.DeploymentStatus.CANCELLED;
import static com.devopshub.deployment.entity.DeploymentStatus.FAILED;
import static com.devopshub.deployment.entity.DeploymentStatus.IN_PROGRESS;
import static com.devopshub.deployment.entity.DeploymentStatus.PENDING;
import static com.devopshub.deployment.entity.DeploymentStatus.ROLLED_BACK;
import static com.devopshub.deployment.entity.DeploymentStatus.SUCCEEDED;
import static org.assertj.core.api.Assertions.assertThat;

class DeploymentStatusTest {

    @Test
    void allowsOnlyTheDocumentedMoves() {
        assertThat(PENDING.allowedNext()).containsExactlyInAnyOrder(IN_PROGRESS, CANCELLED);
        assertThat(IN_PROGRESS.allowedNext()).containsExactlyInAnyOrder(SUCCEEDED, FAILED, CANCELLED);
        assertThat(SUCCEEDED.allowedNext()).containsExactly(ROLLED_BACK);
    }

    @Test
    void terminalStatesAreDeadEnds() {
        for (DeploymentStatus s : new DeploymentStatus[]{FAILED, CANCELLED, ROLLED_BACK}) {
            assertThat(s.allowedNext()).isEmpty();
            assertThat(s.isFinished()).isTrue();
        }
    }

    @Test
    void cannotSkipOrGoBackwards() {
        assertThat(PENDING.canTransitionTo(SUCCEEDED)).isFalse();
        assertThat(SUCCEEDED.canTransitionTo(IN_PROGRESS)).isFalse();
        assertThat(FAILED.canTransitionTo(PENDING)).isFalse();
    }

    @Test
    void activeMeansOccupyingTheEnvironment() {
        assertThat(PENDING.isActive()).isTrue();
        assertThat(IN_PROGRESS.isActive()).isTrue();
        assertThat(SUCCEEDED.isActive()).isFalse();
    }
}
