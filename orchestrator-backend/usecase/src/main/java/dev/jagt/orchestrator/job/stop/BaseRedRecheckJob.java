package dev.jagt.orchestrator.job.stop;

import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.stop.StopEndings;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Runs the project's own command again for every task stopped on a red base, so the stop ends once
 * the base passes. A stop older than {@link #WINDOW} is left to the human.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class BaseRedRecheckJob implements TaskJob {

  static final Duration WINDOW = Duration.ofDays(3);

  private final Verification verification;
  private final StopEndings endings;
  private final Clock clock;

  @Override
  public String id() {
    return "base-red-recheck";
  }

  @Override
  public String describe() {
    return "run the verify command again for a task stopped on a red base, and end the stop once"
        + " it passes";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(15);
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public Watch watch() {
    return Watch.defaults().withStops(StopKind.VERIFY_READ);
  }

  @Override
  public void run(String taskId, TaskState task) {
    TaskStop stop = task.work().stop();
    if (stop == null || clock.millis() - stop.at() > WINDOW.toMillis()) {
      return;
    }
    if (!verification.failures(task, () -> {}).isEmpty()) {
      return;
    }
    endings
        .endOnVerifyRead(taskId)
        .ifPresent(ended ->
            log.atInfo()
                .setMessage("stop voided by read")
                .addKeyValue("task", taskId)
                .addKeyValue("trigger", ended.trigger())
                .addKeyValue("read", "verify command")
                .log());
  }
}
