package dev.jagt.orchestrator.service.launch;

import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** The words and the builder of a task a launch creates. */
final class NewTaskShape {

  /** A ticket titles a card in a line; a task somebody typed gets the same room and no more. */
  private static final int TITLE_MAX = 80;

  private NewTaskShape() {}

  /** The card's own words for a task no tracker titled. */
  static String titleOf(String written) {
    String head = written.strip().lines().findFirst().orElse("").strip();
    return head.length() <= TITLE_MAX ? head : head.substring(0, TITLE_MAX).strip() + "…";
  }

  static NewTask.NewTaskBuilder newTask(
      String taskId, List<String> projectKeys, String instructions, LaunchRequest request) {
    NewTask.NewTaskBuilder builder =
        projectKeys.isEmpty()
            ? NewTask.unplacedBuilder(taskId)
            : NewTask.builder(taskId, projectKeys.get(0))
                .alsoIn(projectKeys.subList(1, projectKeys.size()));
    return builder
        .instructions(instructions)
        .mode(request.mode())
        .branchStrategy(request.strategy())
        .baseBranch(request.baseBranch());
  }

  static String withNotes(String instructions, @Nullable String notes) {
    return notes == null || notes.isBlank()
        ? instructions
        : instructions + "\n\nAdditional instructions from the human:\n" + notes;
  }

  static String choice(BranchStrategy strategy) {
    return strategy.id() + " (" + strategy.hint() + ")";
  }
}
