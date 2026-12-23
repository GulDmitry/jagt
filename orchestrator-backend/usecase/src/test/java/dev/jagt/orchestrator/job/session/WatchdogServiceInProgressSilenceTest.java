package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.job.TestWatchdogTaskBuilder.watchedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.flow.session.Silence;
import dev.jagt.orchestrator.job.idlesession.SessionEndings;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WatchdogServiceInProgressSilenceTest {

  @TempDir private Path root;

  private WatchdogWorldModel world;

  @BeforeEach
  void givenInProgressTaskWhoseWindowReadsAsUnread() {
    world = new WatchdogWorldModel(root);
    world.readsAsUnread();
    world.getState().putTask("ABC-1", watchedTask().build());
  }

  @Test
  void recordsTheQuietTheReadFoundOnTheSessionSoBothSurfacesShowIt() {
    world.getWatchdog().run();

    assertThat(Liveness.silentSince(world.getState().task("ABC-1").orElseThrow())).isEqualTo(1_000);
  }

  @Test
  void writesNothingOnTheTicksThatFindTheSameVerdictAsTheOneBefore() {
    AtomicInteger writes = new AtomicInteger();
    StateService counted = stateService().withRoot(root).build(_ -> writes.incrementAndGet());
    WatchdogService counting =
        TestWatchdogServiceBuilder.watchdogService()
            .withRoot(root)
            .build(counted, world.getProbe(), new FakeClock(), mock(SessionEndings.class));

    counting.run();
    counting.run();
    counting.run();

    assertThat(writes).hasValue(1);
  }

  @Test
  void recordsSilenceWhereNothingWasReportedAtAll() {
    world.getWatchdog().run();

    assertThat(Silence.silent(world.getState().task("ABC-1").orElseThrow())).isTrue();
  }

  @Test
  void namesTheRunningProcessInTheQuietOfSessionThatMovedNothingWhileItsWindowRuns() {
    when(world.getProbe().read(anyString(), any(), anyLong(), anyLong()))
        .thenReturn(new SessionSign.Read(Session.Window.State.RUNNING, 0, 0, 1_000, 300_000, null));

    world.getWatchdog().run();

    assertThat(Silence.silentBecause(world.getState().task("ABC-1").orElseThrow()))
        .isEqualTo("no sign of life, process running");
  }

  @Test
  void endsGoneVerdictOnTheCardWhenTheWorktreeCallsMcp() {
    WatchdogService atTenThousand =
        world.watchdogAt(Clock.fixed(Instant.ofEpochMilli(10_000), ZoneOffset.UTC));
    world.signed("ABC-1", new SessionSign.Ended("boom"), 5_000);

    atTenThousand.run();
    boolean silentAfterEnd = Silence.silent(world.getState().task("ABC-1").orElseThrow());
    world
        .getState()
        .updateTask(
            "ABC-1",
            task ->
                world
                    .getTurns()
                    .signed(
                        task.withStanding(s -> s.touched(9_000)), new SessionSign.Called(), 9_000));
    atTenThousand.run();

    assertThat(silentAfterEnd).isTrue();
    assertThat(Silence.silent(world.getState().task("ABC-1").orElseThrow())).isFalse();
  }
}
