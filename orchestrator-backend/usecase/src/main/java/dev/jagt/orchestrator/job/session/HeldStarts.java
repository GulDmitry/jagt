package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.service.launch.PendingStarts;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.task.launch.Launched;
import dev.jagt.orchestrator.task.launch.PendingStart;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Runs the oldest start a human's command left waiting for memory once one more session fits; the
 * next waits for the next read of the memory. A start that comes to nothing at its late run stays
 * as an interrupted one naming why, since no human is there to read the refusal.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HeldStarts implements BackgroundJob {

  private static final String KEPT = "kept as an interrupted start for resume or discard";

  private final PendingStarts starts;
  private final StartGate gate;
  private final TaskLauncher launcher;
  private final JobFaults faults;

  @Override
  public String id() {
    return "held-starts";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "run the oldest start held back for memory once one more session fits";
  }

  @Override
  public Duration every() {
    return Duration.ofSeconds(5);
  }

  @Override
  public void run() {
    List<PendingStart> waiting = starts.waiting();
    if (waiting.isEmpty() || gate.shortage().isPresent()) {
      return;
    }
    PendingStart next = waiting.getFirst();
    try {
      Launched launched = launcher.resumeStart(next.key());
      if (!launched.created() && launched.reason() != Launched.Reason.WAITING) {
        keep(next, launched.message());
      }
    } catch (IllegalArgumentException | IllegalStateException failed) {
      String cause = Causes.of(failed);
      log.atWarn()
          .setMessage("held start threw")
          .addKeyValue("key", next.key())
          .addKeyValue("cause", cause)
          .addKeyValue("effect", KEPT)
          .log();
      faults.faulted(cause);
      starts.failed(next, cause);
    }
  }

  private void keep(PendingStart start, String cause) {
    log.atWarn()
        .setMessage("held start refused")
        .addKeyValue("key", start.key())
        .addKeyValue("cause", cause)
        .addKeyValue("effect", KEPT)
        .log();
    starts.failed(start, cause);
  }
}
