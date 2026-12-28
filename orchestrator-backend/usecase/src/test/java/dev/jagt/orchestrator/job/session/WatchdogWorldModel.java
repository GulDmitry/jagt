package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.job.session.TestWatchdogServiceBuilder.watchdogService;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.TurnMoves;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.job.idlesession.SessionEndings;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.presence.SessionProbe;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Clock;
import lombok.Getter;

/** A watchdog over an empty state, reading sessions through a mock probe. */
@Getter
public final class WatchdogWorldModel {

  private final Path root;
  private final SessionProbe probe = mock(SessionProbe.class);
  private final long now = new FakeClock().millis();
  private final TurnMoves turns =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {})
          .turns();
  private final StateService state;
  private final WatchdogService watchdog;

  public WatchdogWorldModel(Path root) {
    this.root = root;
    state = stateService().withRoot(root).build();
    watchdog =
        watchdogService()
            .withRoot(root)
            .build(state, probe, new FakeClock(), mock(SessionEndings.class));
  }

  public void readsAsUnread() {
    when(probe.read(anyString(), any(), anyLong(), anyLong()))
        .thenReturn(
            new SessionSign.Read(Session.Window.State.UNREAD, 0, 0, 1_000, 300_000, null, null));
  }

  public void signed(String taskId, SessionSign sign, long at) {
    state.updateTask(taskId, task -> turns.signed(task, sign, at));
  }

  public WatchdogService watchdogAt(Clock clock) {
    return watchdogService().withRoot(root).build(state, probe, clock, mock(SessionEndings.class));
  }
}
