package dev.jagt.orchestrator.port;

import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;

/** What the machine needs of wherever tasks are kept: find one, and change one. */
public interface TaskStore {

  /** The task, or empty when nothing by that id is registered. */
  Optional<TaskState> task(String taskId);

  /** The id a short alias stands for, or the argument itself when it is already an id. */
  String canonicalTaskId(String idOrAlias);
}
