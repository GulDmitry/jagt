package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.job.TestWatchdogTaskBuilder.watchedTask;
import static dev.jagt.orchestrator.job.session.TestSessionVerdictBuilder.sessionVerdict;
import static dev.jagt.orchestrator.job.session.TestWatchdogServiceBuilder.watchdogService;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.job.idlesession.SessionEndings;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WatchdogServiceTest {

  @TempDir private Path root;

  private WatchdogWorldModel world;

  @BeforeEach
  void givenWatchdogOverAnEmptyState() {
    world = new WatchdogWorldModel(root);
  }

  @Test
  void watchesOnlyTheStatusesInWhichAnAgentIsSupposedToBeWorking() {
    assertThat(Arrays.stream(TaskStatus.values()).filter(WatchdogService::watches).toList())
        .containsExactly(TaskStatus.NEW, TaskStatus.IN_PROGRESS, TaskStatus.SHIPPING);
  }

  @Test
  void readsTheSessionOfTaskWhoseStatusIdlesByDesign() {
    world
        .getState()
        .putTask(
            "ABC-1", watchedTask().withStatus(TaskStatus.REVIEW_PENDING).withLastActive(0).build());

    world.getWatchdog().run();

    verify(world.getProbe()).read(anyString(), any(), anyLong(), anyLong());
  }

  @Test
  void readsNothingOfClosedTask() {
    world
        .getState()
        .putTask("ABC-1", watchedTask().withStatus(TaskStatus.DONE).withLastActive(0).build());

    world.getWatchdog().run();

    verify(world.getProbe(), never()).read(anyString(), any(), anyLong(), anyLong());
  }

  @Test
  void offersEveryOpenTaskToTheIdleEnding() {
    var task = watchedTask().withStatus(TaskStatus.REVIEW_PENDING).withLastActive(0).build();
    world.getState().putTask("ABC-1", task);
    SessionEndings endings = mock(SessionEndings.class);
    WatchdogService watchdog =
        new WatchdogService(
            world.getState(),
            sessionVerdict().build(world.getState(), world.getProbe()),
            new FakeClock(),
            endings);

    watchdog.run();

    verify(endings).endIfIdle("ABC-1", world.getState().task("ABC-1").orElseThrow());
  }

  @Test
  void writesNothingOnTheTicksOfTaskThatKeepsMoving() {
    world.getState().putTask("ABC-1", watchedTask().withLastActive(0).build());
    AtomicInteger writes = new AtomicInteger();
    StateService counted = stateService().withRoot(root).build(_ -> writes.incrementAndGet());
    when(world.getProbe().read(anyString(), any(), anyLong(), anyLong()))
        .thenReturn(new SessionSign.Read(Session.Window.State.UNREAD, 0, 0, 0, 300_000, null));
    WatchdogService counting =
        watchdogService()
            .withRoot(root)
            .build(counted, world.getProbe(), new FakeClock(), mock(SessionEndings.class));

    counting.run();
    counting.run();

    assertThat(writes).hasValue(0);
  }

  @Test
  void alertsNobodyAndKeepsItsVerdictWhereTheSessionsWindowsCannotBeListed() {
    world
        .getState()
        .putTask(
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                .standing(sb -> sb.lastActiveAt(1_000))
                .work(wb -> wb.session(Session.defaults().withQuietSince(1_000)))
                .build());
    when(world.getProbe().read(anyString(), any(), anyLong(), anyLong()))
        .thenThrow(
            new WindowsUnreadable("tmux list-windows jagt failed (exit 1): server timed out"));

    world.getWatchdog().run();

    assertThat(SessionPhase.silentSince(world.getState().task("ABC-1").orElseThrow()))
        .isEqualTo(1_000);
  }
}
