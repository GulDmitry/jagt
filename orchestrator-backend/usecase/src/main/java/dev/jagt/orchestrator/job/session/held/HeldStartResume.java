package dev.jagt.orchestrator.job.session.held;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.service.launch.pending.PendingStarts;
import dev.jagt.orchestrator.task.launch.Launched;
import dev.jagt.orchestrator.task.launch.PendingStart;
import dev.jagt.orchestrator.task.observe.Writing;
import java.io.UncheckedIOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Resumes one held start; one that comes to nothing stays as an interrupted start naming why. */
@Service
@RequiredArgsConstructor
@Slf4j
public class HeldStartResume {

  private static final String KEPT = "kept as an interrupted start for resume or discard";

  private final TaskLauncher launcher;
  private final PendingStarts starts;

  JobOutcome resume(PendingStart start) {
    try {
      Launched launched = launcher.resumeStart(start.key());
      return launched.created() || launched.reason() == Launched.Reason.WAITING
          ? JobOutcome.ran()
          : JobOutcome.of(keep(start, launched.message()));
    } catch (IllegalArgumentException | IllegalStateException | UncheckedIOException failed) {
      String cause = Causes.of(failed);
      log.atWarn()
          .setMessage("held start threw")
          .addKeyValue("key", start.key())
          .addKeyValue("cause", cause)
          .addKeyValue("effect", KEPT)
          .log();
      return JobOutcome.faulted(cause + keptCause(starts.failed(start, cause)));
    }
  }

  private static String keptCause(Writing kept) {
    return kept instanceof Writing.Unwritten unwritten ? "; not kept: " + unwritten.cause() : "";
  }

  private Writing keep(PendingStart start, String cause) {
    log.atWarn()
        .setMessage("held start refused")
        .addKeyValue("key", start.key())
        .addKeyValue("cause", cause)
        .addKeyValue("effect", KEPT)
        .log();
    return starts.failed(start, cause);
  }
}
