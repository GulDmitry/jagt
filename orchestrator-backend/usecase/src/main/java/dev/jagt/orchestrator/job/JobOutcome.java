package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.port.assistant.Answer;
import java.util.List;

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

  static JobOutcome skipped(String why) {
    return new Skipped(why);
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
  record Faulted(String cause) implements JobOutcome {}

  /**
   * What the run was for no longer exists, such as a task folder or worktree {@code done} removed.
   */
  record Gone(String what) implements JobOutcome {}

  /** The run could not start; {@code why} says what it waits on. */
  record Skipped(String why) implements JobOutcome {}
}
