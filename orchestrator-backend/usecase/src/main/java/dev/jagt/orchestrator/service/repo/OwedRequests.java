package dev.jagt.orchestrator.service.repo;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.worktree.change.TargetBranch;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.RepoChange;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * What a task's repositories hold that git can say: the tips pushed and the requests still owed.
 */
@Component
@RequiredArgsConstructor
public class OwedRequests {

  private final StateService stateService;
  private final ConfigService configService;
  private final WorktreeChanges worktreeChanges;

  /**
   * The commit each request's branch last had pushed, one per repository; blank where the
   * repository cannot name every one.
   */
  public String pushedTips(String taskId) {
    return stateService.task(taskId).map(worktreeChanges::pushedTips).orElse("");
  }

  /**
   * The projects among these repositories with no request though one is owed: a repository with no
   * code host, or with no change, is owed none.
   *
   * @throws ChangeUnread where git cannot say whether one holds a change
   */
  public List<String> owingRequest(TaskState task) {
    ConfigFile config = configService.load();
    List<String> owing = new ArrayList<>();
    for (TaskRepo repo : task.repos()) {
      String project = Objects.requireNonNull(repo.project());
      if (!repo.hasReviewRequest()
          && !config.hasNoCodeHost(project)
          && holdsChange(task, repo, project)) {
        owing.add(project);
      }
    }
    return owing;
  }

  private boolean holdsChange(TaskState task, TaskRepo repo, String project) {
    RepoChange change =
        worktreeChanges.snapshot(
            project,
            Objects.requireNonNull(repo.worktreePath()),
            TargetBranch.of(task, configService.project(project)));
    return switch (change) {
      case RepoChange.Read read -> read.holdsChange();
      case RepoChange.Unreadable unreadable -> throw new ChangeUnread(unreadable);
      case null -> throw new IllegalStateException("no snapshot of " + project);
    };
  }

  /** Each placed repository's change, read once. */
  Map<String, RepoChange> changes(TaskState task) {
    return worktreeChanges.snapshot(task);
  }

  String targetOf(TaskState task, String project) {
    return TargetBranch.of(task, configService.project(project));
  }

  Path projectPath(String project) {
    return Path.of(configService.project(project).path()).toAbsolutePath().normalize();
  }
}
