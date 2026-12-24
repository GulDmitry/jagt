package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.job.TestWatchdogTaskBuilder.watchedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.flow.session.Silence;
import dev.jagt.orchestrator.task.session.Session;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class WatchdogServiceEndingProcessTest {
  @TempDir private Path root;

  private WatchdogWorldModel world;

  @BeforeEach
  void givenWatchdogOverAnEmptyState() {
    world = new WatchdogWorldModel(root);
  }

  @ParameterizedTest
  @EnumSource(
      value = Session.Window.State.class,
      names = {"DEAD_SHELL", "MISSING"})
  void endsTheSessionOfTaskInProgressWhoseWindowHoldsNoAgentProcess(Session.Window.State window) {
    world.getState().putTask("ABC-1", watchedTask().withLastActive(world.getNow()).build());
    when(world.getProbe().read(anyString(), any(), anyLong(), anyLong()))
        .thenReturn(
            new SessionSign.Read(window, 0, 0, world.getNow(), 300_000, "Error: bad config", null));

    world.getWatchdog().run();

    assertThat(Liveness.phase(world.getState().task("ABC-1").orElseThrow().work().session()))
        .isEqualTo(SessionPhase.GONE);
    assertThat(Silence.silentBecause(world.getState().task("ABC-1").orElseThrow()))
        .isEqualTo("the session ended: Error: bad config");
  }
}
