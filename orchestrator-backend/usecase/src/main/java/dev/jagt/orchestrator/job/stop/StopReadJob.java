package dev.jagt.orchestrator.job.stop;

import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Reads the checks of every task stopped by an outside condition, so the stop can end once the host
 * is well.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class StopReadJob implements TaskJob {

  private final StopReads reads;
  private final JobFaults faults;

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
  public void run(String taskId, TaskState task) {
    probe(taskId);
  }

  // one task's failed read must not stop the others': any failure is the job's fault
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private void probe(String taskId) {
    try {
      reads.probe(taskId);
    } catch (RuntimeException e) {
      faults.faulted(Causes.of(e));
      log.atWarn()
          .setMessage("stop read failed")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "read again in 5 minutes")
          .log();
    }
  }
}
