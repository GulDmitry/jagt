package dev.jagt.orchestrator.job.stop;

import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Reads the checks of every task stopped by an outside condition, so the stop can end once the host
 * is well.
 */
@Service
@RequiredArgsConstructor
public class StopReadJob implements TaskJob {

  private final StopReads reads;

  @Override
  public String id() {
    return "stop-read";
  }

  @Override
  public String describe() {
    return "read the checks of a task stopped by an outside condition, and end the stop once the"
        + " host is well";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(5);
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public Watch watch() {
    return Watch.defaults().withStops(StopKind.HOST_READ);
  }

  @Override
  public JobOutcome run(String taskId, TaskState task) {
    try {
      reads.probe(taskId);
      return JobOutcome.ran();
    } catch (PortFailure e) {
      return JobOutcome.faulted(Causes.of(e));
    }
  }
}
