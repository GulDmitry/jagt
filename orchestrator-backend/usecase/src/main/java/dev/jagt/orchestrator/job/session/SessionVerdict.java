package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.port.terminal.SessionHost;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.presence.SessionProbe;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.text.Blank;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Records what a read of a task's session found, and alerts for the silence it shows. */
@Service
@RequiredArgsConstructor
class SessionVerdict {

  private final StateService stateService;
  private final OrchestratorProperties properties;
  private final SessionProbe probe;
  private final SilenceAlert silence;

  Duration every() {
    return probe.every();
  }

  void verdict(String taskId, TaskState task, long now) {
    if (StageStatuses.finished(task.standing().status())) {
      return;
    }
    long staleMs = properties.watchdog().staleAfter().toMillis();
    SessionSign.Read read;
    try {
      read = probe.read(taskId, task, staleMs, now);
    } catch (SessionHost.WindowsUnreadable _) {
      return;
    }
    Generation started = Generation.of(Generation.Kind.SESSION_START, task);
    stateService.reduce(
        taskId, (reducer, current) -> reducer.turns().signed(current, started, read, now));
    silence.alert(taskId, stateService.task(taskId).orElse(task), now);
  }

  void ended(String taskId, String printed, long now) {
    String line = Blank.toNull(printed);
    SessionSign.Ended sign = new SessionSign.Ended(line == null ? null : OneLine.clipped(line));
    SessionSign.Read unread =
        new SessionSign.Read(
            Session.Window.State.UNREAD,
            0,
            0,
            0,
            properties.watchdog().staleAfter().toMillis(),
            null);
    stateService.reduce(
        taskId,
        (reducer, task) ->
            reducer.turns().signed(reducer.turns().signed(task, unread, now), sign, now));
  }
}
