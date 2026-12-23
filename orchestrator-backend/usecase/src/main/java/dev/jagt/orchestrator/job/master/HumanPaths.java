package dev.jagt.orchestrator.job.master;

import dev.jagt.orchestrator.service.worktree.change.KeptPaths;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Whether a task changed a path its project keeps for a human. */
@Component
@RequiredArgsConstructor
class HumanPaths {

  private final KeptPaths kept;

  /** The first such path as {@code project/path}, or {@link KeptPaths#UNREAD}; empty where none. */
  Optional<String> touched(TaskState task) {
    return kept.touched(task, ProjectConfig::humanPaths);
  }
}
