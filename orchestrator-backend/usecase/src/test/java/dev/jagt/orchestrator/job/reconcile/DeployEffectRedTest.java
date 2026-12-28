package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.reconcile.TestPressedDeployBuilder.LANDED;
import static dev.jagt.orchestrator.job.reconcile.TestPressedDeployBuilder.TASK;
import static dev.jagt.orchestrator.job.reconcile.TestPressedDeployBuilder.pressedDeploy;
import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.job.deploy.DeployPress;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

class DeployEffectRedTest {

  @TempDir private Path root;

  private final CodeHost codeHost = Mockito.mock(CodeHost.class);
  private final FakeClock clock = new FakeClock();

  @Test
  void aRedPipelineIsRerunOnceBeforeItIsHandedBack() {
    StateService state = stateService().withRoot(root).build();
    pressedDeploy().withStatus(TaskStatus.DEPLOYED).withTarget(LANDED).build(state, clock);
    state.reduce(
        TASK,
        (reducer, task) ->
            reducer
                .deploys()
                .deployStepped(
                    task, new DeployStep.RedRead("proj", "http://host/p/1"), clock.millis()));
    Mockito.when(codeHost.retryFailed("proj", "http://host/p/1"))
        .thenReturn(new Answer<>(Optional.of("sent"), TokenUsage.NONE));
    DeployEffect effect = new DeployEffect(codeHost, state, clock, Mockito.mock(DeployPress.class));
    ReconcileEffects effects =
        reconcileEffects(state)
            .build(List.of(effect), taskStops().withRoot(root).build(state, clock));

    Decision first = pressedDeploy().reconciled(state, clock);
    effects.apply(TASK, first, 0);
    Decision second = pressedDeploy().reconciled(state, clock);

    assertThat(first).isEqualTo(new Decision.Rerun(new ProgressStep.Deploy()));
    assertThat(second).isEqualTo(new Decision.Stay());
    Mockito.verify(codeHost, Mockito.times(1)).retryFailed("proj", "http://host/p/1");
  }

  @Test
  void aDeployWhosePipelinesStayUnlistablePastTheCeilingStopsUnreadAfterItsOneRetry() {
    StateService state = stateService().withRoot(root).build();
    pressedDeploy().withStatus(TaskStatus.DEPLOYED).withTarget(LANDED).build(state, clock);
    clock.advance(Duration.ofMinutes(5));
    Decision retried = pressedDeploy().reconciled(state, clock);
    clock.advance(Duration.ofMinutes(5));

    Decision stopped = pressedDeploy().reconciled(state, clock);

    assertThat(retried).isEqualTo(new Decision.Retry(new ProgressStep.Deploy()));
    assertThat(stopped)
        .isInstanceOfSatisfying(
            Decision.Stop.class,
            stop -> assertThat(stop.stop().trigger()).isEqualTo(TaskStop.Trigger.DEPLOY_UNREAD));
  }
}
