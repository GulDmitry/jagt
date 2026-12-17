package dev.jagt.orchestrator.job.triage;

import static dev.jagt.orchestrator.job.triage.TestStopTriageJobBuilder.stopTriageJob;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StopTriageJobHeldTest {

  private static final Arbiter.Profile ACT = new Arbiter.Profile(MasterMode.ACT, Set.of());

  @TempDir private Path root;
  private StopTriageWorldModel world;

  @BeforeEach
  void taskStoppedOnShipsWhereTriageIsOn() {
    world = StopTriageWorldModel.of(root);
  }

  @Test
  void pausedTaskIsNotRead() {
    world
        .state()
        .updateTask(
            "ABC-42",
            task ->
                task.withWork(
                    w -> w.withStop(new TaskStop(TaskStop.Trigger.PAUSE, 5, "you paused it"))));

    stopTriageJob()
        .build(world.config(), world.panel(), world.state(), world.paths(), new FakeClock())
        .runOn(world.state().tasks());

    verifyNoInteractions(world.panel());
  }

  @Test
  void stopTheMasterHoldsIsNotReadUntilTheMasterLeavesIt() {
    TaskStop stop = new TaskStop(TaskStop.Trigger.ROUNDS, 5, "4 rounds");
    world.state().updateTask("ABC-42", task -> task.withWork(w -> w.withStop(stop)));
    StopTriageJob job =
        stopTriageJob()
            .withMasterProfile(ACT)
            .build(world.config(), world.panel(), world.state(), world.paths(), new FakeClock());

    job.runOn(world.state().tasks());
    verify(world.panel(), never()).read(anyString(), any(), any(), anyString());

    world
        .state()
        .updateTask(
            "ABC-42",
            task -> task.withWork(w -> w.withMaster(Master.defaults().withAskedStop(stop.key()))));
    job.runOn(world.state().tasks());

    verify(world.panel(), times(1)).read(anyString(), any(), any(), anyString());
  }

  @Test
  void liftThatLooksSafeStillLeavesTheStopStanding() {
    stopTriageJob()
        .build(world.config(), world.panel(), world.state(), world.paths(), new FakeClock())
        .runOn(world.state().tasks());

    assertThat(world.state().task("ABC-42").orElseThrow().work().stopped()).isTrue();
  }
}
