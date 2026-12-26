package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.presence.SessionLedger;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * An agent exiting, or stopped at a prompt, before its harness loads reports nothing; only its
 * window shows it.
 */
@Service
@RequiredArgsConstructor
public class LaunchExits implements TaskJob {

  private final SessionScreens sessions;
  private final WatchdogService watchdog;
  private final SessionLedger ledger;

  @Override
  public String id() {
    return "launch-exits";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "tell an agent that exited before its first report, with the last lines it printed, or"
        + " waits at a prompt jagt never answers";
  }

  @Override
  public Duration every() {
    return Duration.ofSeconds(5);
  }

  @Override
  public Watch watch() {
    return Watch.defaults().withStatuses(TaskStatus.NEW).withStops(StopKind.withoutPause());
  }

  @Override
  public JobOutcome run(String taskId, TaskState task) {
    Reading<String> tail = sessions.exitTail(taskId);
    if (tail instanceof Reading.Read<String>(String printed)) {
      watchdog.ended(taskId, printed);
    } else if (tail instanceof Reading.Gone<String>) {
      askedAtPrompt(taskId, task);
    }
    return JobOutcome.ran();
  }

  private void askedAtPrompt(String taskId, TaskState task) {
    if (sessions.unansweredPrompt(taskId) instanceof Reading.Read<String>(String cause)
        && !task.standing().report().asks()) {
      ledger.sign(
          taskId,
          Generation.of(Generation.Kind.SESSION_START, task),
          new SessionSign.Asked(cause, SessionSign.Asked.Channel.SCREEN));
      watchdog.check(taskId);
    }
  }
}
