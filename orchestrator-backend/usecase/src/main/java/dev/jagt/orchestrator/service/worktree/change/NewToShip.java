package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.RepoChange;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Whether a task owes a ship: a repository holds work no ship has carried, all its work once its
 * request is finished. A repository git could not read owes one.
 */
@Component
@RequiredArgsConstructor
public class NewToShip {

  private final WorktreeChanges changes;

  public boolean holds(TaskState task) {
    Map<String, RepoChange> snapshot = changes.snapshot(task);
    return WorktreeRepos.placed(task).stream()
        .anyMatch(repo -> owes(repo, snapshot.get(repo.project())));
  }

  private static boolean owes(TaskRepo repo, @Nullable RepoChange change) {
    return switch (change) {
      case RepoChange.Read read -> repo.finished() ? read.holdsWork() : read.newToShip();
      case RepoChange.Unreadable _ -> true;
      case null -> throw new IllegalStateException("no snapshot of " + repo.project());
    };
  }
}
