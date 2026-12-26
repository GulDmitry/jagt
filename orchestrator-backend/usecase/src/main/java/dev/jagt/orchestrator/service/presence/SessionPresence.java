package dev.jagt.orchestrator.service.presence;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Reads the task's window into its session record, and answers from the record. */
@Service
@RequiredArgsConstructor
@Slf4j
public class SessionPresence implements AgentPresence {

  private final StateService stateService;
  private final SessionProbe probe;
  private final OrchestratorProperties properties;
  private final Clock clock;

  @Override
  public Reading<Boolean> agentLive(String taskId) {
    TaskState task = stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
    long now = clock.millis();
    SessionSign.Read read;
    try {
      read = probe.read(taskId, task, properties.watchdog().staleAfter().toMillis(), now);
    } catch (WindowsUnreadable unread) {
      log.atWarn()
          .setMessage("window not read")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(unread))
          .addKeyValue("effect", "whether the agent runs is not told")
          .setCause(unread)
          .log();
      return new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
    Generation started = Generation.of(Generation.Kind.SESSION_START, task);
    stateService.reduce(
        taskId, (reducer, current) -> reducer.turns().signed(current, started, read, now));
    Boolean alive =
        stateService.task(taskId).map(current -> current.work().session().alive()).orElse(null);
    if (alive == null) {
      return new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
    return new Reading.Read<>(alive);
  }
}
