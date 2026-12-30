package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.git.OwnTips;
import dev.jagt.orchestrator.service.git.StackedBase;
import dev.jagt.orchestrator.service.git.TreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.ProjectName;
import dev.jagt.orchestrator.task.repo.RepoChange;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Whether a task's worktrees hold work. A round's own account of itself is a claim; this is the
 * measurement jagt can take instead of believing it.
 */
@Service
@RequiredArgsConstructor
public class WorktreeChanges {

  private final WorktreeRepos repos;
  private final TreeChanges treeChanges;
  private final BranchPosition branchPosition;
  private final StackedBase stackedBase;

  /**
   * Every placed repository of the task, read once each, by project. A repository git cannot answer
   * for is {@link RepoChange.Unreadable}, never a guess either way.
   */
  public Map<String, RepoChange> snapshot(TaskState task) {
    Map<String, RepoChange> changes = new LinkedHashMap<>();
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      String project = Objects.requireNonNull(repo.project());
      changes.put(
          project,
          snapshot(
              project,
              Objects.requireNonNull(repo.worktreePath()),
              TargetBranch.of(task, repos.project(project))));
    }
    return changes;
  }

  /** One repository's change against its target. */
  public RepoChange snapshot(String project, String worktreePath, String targetBranch) {
    Path worktree = Path.of(worktreePath);
    return readOr(
        worktreePath,
        () -> {
          Path projectPath = repos.projectPath(project);
          boolean trackedChanged = treeChanges.hasTrackedChanges(projectPath, worktree);
          return new RepoChange.Read(
              new ProjectName(project),
              trackedChanged,
              !trackedChanged && treeChanges.hasUncommittedChanges(projectPath, worktree),
              branchPosition.aheadOfTarget(projectPath, worktree, targetBranch),
              branchPosition.unpublished(projectPath, worktree));
        },
        new RepoChange.Unreadable(new ProjectName(project), RepoChange.Cause.FAILED));
  }

  /** Every repository's {@link TreeChanges#treeState}; EMPTY where git could not answer for one. */
  public Optional<String> state(TaskState task) {
    StringBuilder state = new StringBuilder();
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      try {
        state
            .append(
                treeChanges.treeState(
                    repos.projectPath(Objects.requireNonNull(repo.project())),
                    Path.of(repo.worktreePath())))
            .append(';');
        repos.reportReadable(repo.worktreePath());
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        repos.reportUnreadable(repo.worktreePath(), e);
        return Optional.empty();
      }
    }
    return Optional.of(state.toString());
  }

  /**
   * The remote branch this repository's HEAD stands on without the task having recorded it as its
   * base. A worktree git cannot answer for has none: ignorance never refuses a ship.
   */
  public Optional<String> unrecordedBase(
      String project, String worktreePath, String targetBranch, String ownBranch, OwnTips ownTips) {
    return readOr(
        worktreePath,
        () ->
            stackedBase.unrecordedBase(
                repos.projectPath(project),
                Path.of(worktreePath),
                targetBranch,
                ownBranch,
                ownTips),
        Optional.empty());
  }

  /** The task commits jagt's deploy merged into a deploy branch of this project; none if unread. */
  public OwnTips ownTips(String project, String worktreePath, TaskState task) {
    List<String> merges =
        task.work().deploymentOrNone().targets().stream()
            .filter(target -> target.project().equals(project) && target.landed())
            .map(target -> Objects.requireNonNull(target.landing().merge()))
            .toList();
    return merges.isEmpty()
        ? OwnTips.none()
        : readOr(
            worktreePath,
            () -> stackedBase.ownTips(repos.projectPath(project), merges),
            OwnTips.none());
  }

  private <T> T readOr(String worktreePath, Supplier<T> read, T unread) {
    try {
      T result = read.get();
      repos.reportReadable(worktreePath);
      return result;
    } catch (Processes.CommandFailed | IllegalArgumentException e) {
      repos.reportUnreadable(worktreePath, e);
      return unread;
    }
  }

  /**
   * The commit each request's branch last had pushed, one per repository; blank where the
   * repository cannot name every one.
   */
  public String pushedTips(TaskState task) {
    List<String> tips = new java.util.ArrayList<>();
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      if (!repo.hasReviewRequest() || repo.finished()) {
        continue;
      }
      String project = Objects.requireNonNull(repo.project());
      Optional<String> tip = Optional.empty();
      try {
        tip =
            branchPosition.pushedTip(
                repos.projectPath(project), Path.of(Objects.requireNonNull(repo.worktreePath())));
        repos.reportReadable(repo.worktreePath());
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        repos.reportUnreadable(repo.worktreePath(), e);
      }
      if (tip.isEmpty()) {
        return "";
      }
      tips.add(project + "=" + tip.get());
    }
    return String.join(",", tips);
  }
}
