package dev.jagt.orchestrator.config.path;

import dev.jagt.orchestrator.task.launch.TaskName;
import java.nio.file.Path;

/** Where one task's own folders lie. */
@FunctionalInterface
public interface TaskFolders extends PathParts {

  /** Everything of one task: its worktrees, plan baseline, ticket text and scratch. */
  default Path task(String taskId) {
    return taskPaths().task(TaskName.slug(taskId));
  }

  /** The last approved plan of a task. */
  default Path planBaseline(String taskId) {
    return taskPaths().planBaseline(TaskName.slug(taskId));
  }

  /** A task's ticket text as first read. */
  default Path ticketText(String taskId) {
    return taskPaths().ticketText(TaskName.slug(taskId));
  }

  /** The folder a task with no repository plans in. */
  default Path scratch(String taskId) {
    return scratchPaths().scratch(TaskName.slug(taskId));
  }

  default boolean isScratchOf(Path folder, String taskId) {
    return scratchPaths().isScratchOf(folder, TaskName.slug(taskId));
  }
}
