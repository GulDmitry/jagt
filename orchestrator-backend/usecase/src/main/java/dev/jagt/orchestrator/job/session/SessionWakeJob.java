package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.presence.SessionWakes;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.turn.Step;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SessionWakeJob implements BackgroundJob {

  private static final Map<Step, String> LINES =
      Map.of(
          Step.WAKE, "The usage limit has reset.",
          Step.WAIT_OVER, "The wait you asked for is over.");

  private final SessionWakes wakes;
  private final SessionActivity sessions;
  private final StepRelay relay;
  private final JobFaults faults;

  @Override
  public String id() {
    return "session-wake";
  }

  @Override
  public String describe() {
    return "say one line to a session that waits, once its limit resets or its wait is over";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public JobOutcome run() {
    for (SessionWakes.Due due : wakes.takeDue(sessions::composing)) {
      faults.isolated(
          due.taskId(),
          "the session stays stopped",
          () ->
              relay.say(due.taskId(), due.step(), LINES.getOrDefault(due.step(), ""), due.read()));
    }
    return JobOutcome.ran();
  }
}
