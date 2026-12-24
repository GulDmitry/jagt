package dev.jagt.orchestrator.command.builtin;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** A human keeps a verb from one task, or hands it back: the set a task's gate reads. */
@Service
@RequiredArgsConstructor
class TaskWithholding {

  private static final int ONE = 1;

  private final StateService state;

  /** {@code requested} may be blank when the task has exactly one verb left to withhold. */
  String withhold(String taskIdOrAlias, String requested) {
    return set(taskIdOrAlias, requested, true);
  }

  /** {@code requested} may be blank when the task withholds exactly one verb. */
  String release(String taskIdOrAlias, String requested) {
    return set(taskIdOrAlias, requested, false);
  }

  private String set(String taskIdOrAlias, String requested, boolean withheld) {
    String taskId = state.canonicalTaskId(taskIdOrAlias);
    TaskState task = state.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskIdOrAlias));
    List<String> offered = offered(task, withheld);
    String action = requested.isBlank() ? only(offered, taskId) : named(offered, requested);
    state.reduce(
        taskId, (reducer, current) -> reducer.records().withholdingSet(current, action, withheld));
    return withheld
        ? "`" + action + "` is withheld on " + taskId + ": nothing runs it until `release`."
        : "`" + action + "` is released on " + taskId + ".";
  }

  private static List<String> offered(TaskState task, boolean withheld) {
    return withheld
        ? Arrays.stream(TaskAction.values())
            .filter(TaskAction::withholdable)
            .map(TaskAction::id)
            .toList()
        : task.ticket().withheld();
  }

  private static String only(List<String> offered, String taskId) {
    if (offered.isEmpty()) {
      throw Refusal.byState(taskId + " has no action to release.");
    }
    if (offered.size() > ONE) {
      throw Refusal.byState("Name one of: " + String.join(", ", offered) + ".");
    }
    return offered.getFirst();
  }

  private static String named(List<String> offered, String requested) {
    String id = requested.strip();
    if (!offered.contains(id)) {
      throw Refusal.byState(
          offered.isEmpty()
              ? "Nothing is withheld here."
              : "`" + id + "` is not one of: " + String.join(", ", offered) + ".");
    }
    return id;
  }
}
