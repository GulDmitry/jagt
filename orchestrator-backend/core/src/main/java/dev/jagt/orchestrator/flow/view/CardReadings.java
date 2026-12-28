package dev.jagt.orchestrator.flow.view;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.session.Wake;
import dev.jagt.orchestrator.task.text.UtcTime;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * What a card reads from the task alone: what a verb confirms, what the task waits on, what its
 * checks say.
 */
final class CardReadings {

  private CardReadings() {}

  static Map<String, String> confirmations(
      String id, TaskState task, Map<String, String> deployBranches) {
    List<String> targets =
        task.repos().stream()
            .map(repo -> {
              String branch = deployBranches.get(repo.project());
              return repo.project()
                  + " → "
                  + (branch == null || branch.isBlank() ? "no deployBranch in jagt.yml" : branch);
            })
            .toList();
    Map<String, String> confirmations = new LinkedHashMap<>();
    for (TaskAction action : TaskAction.values()) {
      action
          .confirmation(id, targets)
          .ifPresent(question -> confirmations.put(action.id(), question));
    }
    return confirmations;
  }

  static @Nullable String waiting(TaskState task) {
    String startWaits = task.work().turnOrNone().mark(Turn.START_WAITS);
    if (startWaits != null) {
      return startWaits;
    }
    if (task.standing().report() != AgentReport.WAIT) {
      return null;
    }
    String next =
        Wake.parse(task.work().turnOrNone().mark(Wake.MARK))
            .map(wake -> "\nnext try " + UtcTime.clock(wake.at()))
            .orElse("");
    return (task.standing().message() == null ? "waiting" : task.standing().message()) + next;
  }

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
