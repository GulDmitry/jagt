package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.task.observe.Writing;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What one run of a job says of itself; the runner alone logs it, picks the level and counts it.
 */
public sealed interface JobOutcome {

  static JobOutcome ran() {
    return new Ran();
  }

  static JobOutcome faulted(String cause) {
    return new Faulted(cause);
  }

  static JobOutcome gone(String what) {
    return new Gone(what);
  }

  static JobOutcome skipped(String why) {
    return new Skipped(why);
  }

  /** A write that failed or answered nothing is a fault; one whose target was removed is gone. */
  static JobOutcome of(@Nullable Writing write) {
    return switch (write) {
      case null -> faulted("the write returned no outcome");
      case Writing.Written _ -> ran();
      case Writing.Unwritten unwritten -> faulted(unwritten.cause());
      case Writing.Gone gone -> gone(gone.what());
    };
  }

  /** A read that answered nothing and said why is a fault; any other answer is a run. */
  static JobOutcome of(Answer<?> read) {
    return read.facts().isEmpty() && !read.failure().isBlank() ? faulted(read.failure()) : ran();
  }

  /** The first fault of {@code outcomes}, else the first gone, else a run. */
  static JobOutcome settled(List<JobOutcome> outcomes) {
    return outcomes.stream()
        .filter(Faulted.class::isInstance)
        .findFirst()
        .or(() -> outcomes.stream().filter(Gone.class::isInstance).findFirst())
        .orElseGet(JobOutcome::ran);
  }

  /** The run did its work, or had none. */
  record Ran() implements JobOutcome {}

  /** A read or write outside failed; the job counts as failed with {@code cause}. */
  record Faulted(String cause) implements JobOutcome {

    public Faulted {
      cause = Causes.named(cause);
    }
  }

  /**
   * What the run was for no longer exists, such as a task folder or worktree {@code done} removed.
   */
  record Gone(String what) implements JobOutcome {}

  /** The run could not start; {@code why} says what it waits on. */
  record Skipped(String why) implements JobOutcome {}
}
