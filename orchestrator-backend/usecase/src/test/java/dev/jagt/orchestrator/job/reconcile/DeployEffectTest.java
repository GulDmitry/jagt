package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.reconcile.TestPressedDeployBuilder.TASK;
import static dev.jagt.orchestrator.job.reconcile.TestPressedDeployBuilder.pressedDeploy;
import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.job.deploy.DeployPress;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

class DeployEffectTest {

  @TempDir private Path root;

  private final CommandService commands = Mockito.mock(CommandService.class);
  private final FakeClock clock = new FakeClock();

  @Test
  void aDeployPressThatLandedPartialIsFinishedFromItsRecordedStepsOnce() {
    StateService state = stateService().withRoot(root).build();
    pressedDeploy().build(state, clock);
    ActionOrigin[] actedAs = new ActionOrigin[1];
    Mockito.when(commands.execute(TASK, TaskAction.DEPLOY))
        .thenAnswer(_ -> {
          actedAs[0] = OriginContext.current();
          return "deployed";
        });
    DeployEffect effect =
        new DeployEffect(
            Mockito.mock(CodeHost.class),
            state,
            clock,
            new DeployPress(Mockito.mock(ConfigService.class), commands, state));
    ReconcileEffects effects =
        reconcileEffects(state)
            .build(List.of(effect), taskStops().withRoot(root).build(state, clock));
    clock.advance(Duration.ofMinutes(5));

    Decision first = pressedDeploy().reconciled(state, clock);
    effects.apply(TASK, first, 0);
    Decision second = pressedDeploy().reconciled(state, clock);

    assertThat(first).isEqualTo(new Decision.Retry(new ProgressStep.Deploy()));
    assertThat(second).isEqualTo(new Decision.Stay());
    Mockito.verify(commands, Mockito.times(1)).execute(TASK, TaskAction.DEPLOY);
    assertThat(actedAs[0]).isEqualTo(ActionOrigin.JAGT);
  }

  @Test
  void aDeployPastReviewWithAnUnlandedTargetIsNotPressedAgain() {
    StateService state = stateService().withRoot(root).build();
    pressedDeploy().withStatus(TaskStatus.DEPLOYED).build(state, clock);
    DeployEffect effect =
        new DeployEffect(
            Mockito.mock(CodeHost.class),
            state,
            clock,
            new DeployPress(Mockito.mock(ConfigService.class), commands, state));

    effect.retry(TASK);

    Mockito.verifyNoInteractions(commands);
  }
}
