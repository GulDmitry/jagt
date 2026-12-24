package dev.jagt.orchestrator.flow.view;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** What a task's checks say, a red whose retry is armed read as still running. */
final class CheckReading {

  private CheckReading() {}

  /** A red whose retry is armed reads as running: its verdict is not in. */
  static Pipeline pipeline(TaskState task) {
    return awaitingRetry(task).isPresent() ? Pipeline.RUNNING : Pipeline.of(task.checks().read());
  }

  static @Nullable String said(TaskState task) {
    return awaitingRetry(task).map(InfraRetry::reading).orElse(task.checks().read());
  }

  private static Optional<InfraRetry> awaitingRetry(TaskState task) {
    return Pipeline.of(task.checks().read()) == Pipeline.RED
        ? InfraRetry.pending(task.checks().infraRetries())
        : Optional.empty();
  }
}
