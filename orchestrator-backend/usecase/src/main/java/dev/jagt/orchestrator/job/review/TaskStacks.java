package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Stops the container stacks of every worktree a task holds, keeping their volumes. */
@Service
@RequiredArgsConstructor
public class TaskStacks {

  private final WorktreeContainers containers;

  public void suspend(TaskState task) {
    Stream.concat(
            task.repos().stream().map(TaskRepo::worktreePath),
            Stream.of(task.placement().worktreePath()))
        .filter(Objects::nonNull)
        .distinct()
        .map(Path::of)
        .forEach(containers::suspend);
  }
}
