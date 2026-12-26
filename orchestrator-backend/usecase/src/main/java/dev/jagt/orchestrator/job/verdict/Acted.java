package dev.jagt.orchestrator.job.verdict;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.task.observe.Writing;

/** What an act did: whether it moved anything, and how the records it kept were written. */
public record Acted(boolean didMove, Writing written) {

  static Acted moved() {
    return new Acted(true, new Writing.Written());
  }

  static Acted unmoved() {
    return new Acted(false, new Writing.Written());
  }

  Acted and(Writing more) {
    return new Acted(didMove, written.and(more));
  }

  /** The run's outcome: a record unwritten is a fault, one whose worktree is gone a gone run. */
  public JobOutcome outcome() {
    return JobOutcome.of(written);
  }
}
