package dev.jagt.orchestrator.flow.view;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.session.Wake;
import dev.jagt.orchestrator.task.text.UtcTime;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The words of a card's ask that the task alone decides: what a verb confirms, what it waits on.
 */
final class AskTexts {

  private AskTexts() {}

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
    if (task.standing().report() != AgentReport.WAIT) {
      return null;
    }
    String next =
        Wake.parse(task.work().turnOrNone().mark(Wake.MARK))
            .map(wake -> "\nnext try " + UtcTime.clock(wake.at()))
            .orElse("");
    return (task.standing().message() == null ? "waiting" : task.standing().message()) + next;
  }
}
