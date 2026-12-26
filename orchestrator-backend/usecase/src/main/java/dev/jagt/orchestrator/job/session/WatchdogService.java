package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.idlesession.SessionEndings;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Reads every open task's session each tick and ends the ones that idle by design past their cache.
 * What it finds is the session record's, written by the reducer alone.
 */
@Service
@RequiredArgsConstructor
public class WatchdogService implements BackgroundJob {

  private final StateService stateService;
  private final SessionVerdict verdicts;
  private final Clock clock;
  private final SessionEndings endings;

  @Override
  public String id() {
    return "watchdog";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "record what each session's window shows, and end a session idle past its cache where it"
        + " idles by design";
  }

  @Override
  public Duration every() {
    return verdicts.every();
  }

  @Override
  public JobOutcome run() {
    long now = clock.millis();
    Map<String, TaskState> tasks = stateService.tasks();
    tasks.forEach((taskId, task) -> {
      verdicts.verdict(taskId, task, now);
      endings.endIfIdle(taskId, task);
    });
    return JobOutcome.ran();
  }

  /**
   * One task on its own, for a session that just reported itself and must not wait out the
   * interval.
   */
  public void check(String taskId) {
    stateService.task(taskId).ifPresent(task -> verdicts.verdict(taskId, task, clock.millis()));
  }

  /** An agent that exited without a word from its harness, told by what it printed last. */
  public void ended(String taskId, String printed) {
    verdicts.ended(taskId, printed, clock.millis());
    check(taskId);
  }
}
