package dev.jagt.orchestrator.port;

import dev.jagt.orchestrator.task.observe.Reading;

/** Why git must not run for a task yet, as a read of what git obeys now just found. */
@FunctionalInterface
public interface GitDistrust {

  /**
   * {@code Read} holding why git must not run, {@code Gone} where git obeys what a human trusted,
   * {@code Unreadable} where the state cannot be read.
   */
  Reading<String> distrusted(String taskId);
}
