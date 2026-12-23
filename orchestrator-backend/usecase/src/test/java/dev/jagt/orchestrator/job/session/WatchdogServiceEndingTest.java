package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.job.TestWatchdogTaskBuilder.watchedTask;
import static dev.jagt.orchestrator.job.session.TestWatchdogServiceBuilder.watchdogService;
import static dev.jagt.orchestrator.service.presence.TestSessionProbeBuilder.sessionProbe;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.job.idlesession.SessionEndings;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.presence.DowntimeRecord;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class WatchdogServiceEndingTest {

  @TempDir private Path root;

  private WatchdogWorldModel world;

  @BeforeEach
  void givenWatchdogOverAnEmptyState() {
    world = new WatchdogWorldModel(root);
  }

  @Test
  void missingWindowBeforeFreshSessionsFirstReadIsNotAnEnding() {
    world.getState().putTask("ABC-1", watchedTask().withLastActive(world.getNow()).build());
    world.getState().updateTask("ABC-1", world.getTurns()::sessionStartedOver);
    when(world.getProbe().read(anyString(), any(), anyLong(), anyLong()))
        .thenReturn(
            new SessionSign.Read(
                Session.Window.State.MISSING, 0, 0, world.getNow(), 300_000, null));

    world.getWatchdog().run();

    assertThat(Liveness.phase(world.getState().task("ABC-1").orElseThrow().work().session()))
        .isNotEqualTo(SessionPhase.GONE);
  }

  @ParameterizedTest
  @EnumSource(
      value = Session.Window.State.class,
      names = {"DEAD_SHELL", "MISSING"})
  void endsTheSessionOfTaskInProgressWhoseWindowHoldsNoAgentProcess(Session.Window.State window) {
    world.getState().putTask("ABC-1", watchedTask().withLastActive(world.getNow()).build());
    when(world.getProbe().read(anyString(), any(), anyLong(), anyLong()))
        .thenReturn(
            new SessionSign.Read(window, 0, 0, world.getNow(), 300_000, "Error: bad config"));

    world.getWatchdog().run();

    assertThat(Liveness.phase(world.getState().task("ABC-1").orElseThrow().work().session()))
        .isEqualTo(SessionPhase.GONE);
    assertThat(Liveness.silentBecause(world.getState().task("ABC-1").orElseThrow()))
        .isEqualTo("the session ended: Error: bad config");
  }

  @Test
  void endsSessionThatPrintedNothingWithNoCauseRatherThanAnEmptyOne() {
    world
        .getState()
        .putTask("ABC-1", watchedTask().withStatus(TaskStatus.NEW).withLastActive(0).build());

    world.getWatchdog().ended("ABC-1", " ");

    assertThat(
            Objects.requireNonNull(
                    world.getState().task("ABC-1").orElseThrow().work().session().halt())
                .cause())
        .isNull();
  }

  @Test
  void marksTheSessionStoppedAtOnceWhenItEndedRatherThanAtTheNextTick() {
    world.getState().putTask("ABC-1", watchedTask().withLastActive(0).build());

    world.getWatchdog().ended("ABC-1", "Error: usage limit");

    assertThat(Liveness.silentBecause(world.getState().task("ABC-1").orElseThrow()))
        .isEqualTo("the session ended: Error: usage limit");
  }

  @Test
  void endsTheSessionOfKilledAgentNamingWhatItPrintedLast() {
    world.getState().putTask("ABC-42", watchedTask().withLastActive(world.getNow()).build());
    SessionScreens sessions = mock(SessionScreens.class);
    when(sessions.windowState("ABC-42")).thenReturn(WindowScreen.WindowState.DEAD_SHELL);
    when(sessions.exitTail("ABC-42")).thenReturn(Optional.of("zsh: killed agent"));

    watchdogService()
        .withRoot(root)
        .build(
            world.getState(),
            sessionProbe().build(mock(ConfigService.class), sessions, mock(DowntimeRecord.class)),
            new FakeClock(),
            mock(SessionEndings.class))
        .run();

    TaskState task = world.getState().task("ABC-42").orElseThrow();
    assertThat(Liveness.phase(task.work().session())).isEqualTo(SessionPhase.GONE);
    assertThat(Liveness.silentBecause(task)).isEqualTo("the session ended: zsh: killed agent");
  }

  @Nested
  class WhereTheSessionIsRestartedWhileItsWindowIsRead {

    @BeforeEach
    void givenWindowReadAsNotGoneThatRestartsTheSession() {
      world.getState().putTask("ABC-1", watchedTask().withLastActive(world.getNow()).build());
      when(world.getProbe().read(anyString(), any(), anyLong(), anyLong()))
          .thenAnswer(_ -> {
            world.getState().updateTask("ABC-1", world.getTurns()::sessionStartedOver);
            return new SessionSign.Read(
                Session.Window.State.DEAD_SHELL, 0, 0, world.getNow(), 300_000, null);
          });
    }

    @Test
    void leavesSessionRestartedWhileItsWindowWasReadAsNotGone() {
      world.getWatchdog().run();

      assertThat(Liveness.phase(world.getState().task("ABC-1").orElseThrow().work().session()))
          .isNotEqualTo(SessionPhase.GONE);
    }

    @Test
    void leavesSessionRestartedTwiceWhileItsWindowWasReadAsNotGone() {
      world.getState().updateTask("ABC-1", world.getTurns()::sessionStartedOver);

      world.getWatchdog().run();

      assertThat(Liveness.phase(world.getState().task("ABC-1").orElseThrow().work().session()))
          .isNotEqualTo(SessionPhase.GONE);
    }
  }
}
