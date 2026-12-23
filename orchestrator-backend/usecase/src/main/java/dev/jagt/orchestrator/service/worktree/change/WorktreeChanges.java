package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.git.StackedBase;
import dev.jagt.orchestrator.service.git.TreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.ProjectName;
import dev.jagt.orchestrator.task.repo.RepoChange;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.Collection;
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

  private final ConfigService configService;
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
              TargetBranch.of(task, configService.project(project))));
    }
    return changes;
  }

  /** One repository's change against its target. */
  public RepoChange snapshot(String project, String worktreePath, String targetBranch) {
    Path worktree = Path.of(worktreePath);
    return readOr(
        worktreePath,
        () -> {
          Path projectPath = WorktreeRepos.projectPath(configService, project);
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

  /**
   * ANY repository of the task, since one changed file anywhere is a diff for the human to read. A
   * worktree git cannot answer for counts as CLEAN here: a failed probe must not invert an agent's
   * own report.
   */
  public boolean anyUncommitted(TaskState task) {
    return uncommitted(task).orElse(false);
  }

  /**
   * The same measurement for a caller that may not act on ignorance: EMPTY where git could not
   * answer for some worktree, which is a third answer and never the same as finding nothing there.
   */
  public Optional<Boolean> uncommitted(TaskState task) {
    Collection<RepoChange> changes = snapshot(task).values();
    if (changes.stream().anyMatch(RepoChange.Unreadable.class::isInstance)) {
      return Optional.empty();
    }
    return Optional.of(
        changes.stream()
            .anyMatch(change -> change instanceof RepoChange.Read read && read.uncommitted()));
  }

  /** Every repository's {@link TreeChanges#treeState}; EMPTY where git could not answer for one. */
  public Optional<String> state(TaskState task) {
    StringBuilder state = new StringBuilder();
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      try {
        state
            .append(
                treeChanges.treeState(
                    WorktreeRepos.projectPath(
                        configService, Objects.requireNonNull(repo.project())),
                    Path.of(repo.worktreePath())))
            .append(';');
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        WorktreeRepos.reportUnreadable(repo.worktreePath(), e);
        return Optional.empty();
      }
    }
    return Optional.of(state.toString());
  }

  /**
   * Whether this repository holds any work: an untracked file included, or commits its target does
   * not hold. A worktree git cannot answer for counts as HOLDING work, so none is left on
   * ignorance.
   */
  public boolean holdsWork(String project, String worktreePath, String targetBranch) {
    return !(snapshot(project, worktreePath, targetBranch) instanceof RepoChange.Read read)
        || read.holdsWork();
  }

  /**
   * The remote branch this repository's HEAD stands on without the task having recorded it as its
   * base. A worktree git cannot answer for has none: ignorance never refuses a ship.
   */
  public Optional<String> unrecordedBase(
      String project, String worktreePath, String targetBranch, String ownBranch) {
    return readOr(
        worktreePath,
        () ->
            stackedBase.unrecordedBase(
                WorktreeRepos.projectPath(configService, project),
                Path.of(worktreePath),
                targetBranch,
                ownBranch),
        Optional.empty());
  }

  private <T> T readOr(String worktreePath, Supplier<T> read, T unread) {
    try {
      return read.get();
    } catch (Processes.CommandFailed | IllegalArgumentException e) {
      WorktreeRepos.reportUnreadable(worktreePath, e);
      return unread;
    }
  }

  /**
   * Whether some repository holds work no ship has carried yet: uncommitted changes, or a HEAD its
   * remote branch lacks. A worktree git cannot answer for counts as holding it, as in {@link
   * #holdsWork}.
   */
  public boolean anythingNewToShip(TaskState task) {
    Map<String, RepoChange> changes = snapshot(task);
    return WorktreeRepos.placed(task).stream()
        .anyMatch(repo -> carries(repo, Objects.requireNonNull(changes.get(repo.project()))));
  }

  private static boolean carries(TaskRepo repo, RepoChange change) {
    if (!(change instanceof RepoChange.Read read)) {
      return true;
    }
    return repo.finished() ? read.holdsWork() : read.newToShip();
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
                WorktreeRepos.projectPath(configService, project),
                Path.of(Objects.requireNonNull(repo.worktreePath())));
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        WorktreeRepos.reportUnreadable(repo.worktreePath(), e);
      }
      if (tip.isEmpty()) {
        return "";
      }
      tips.add(project + "=" + tip.get());
    }
    return String.join(",", tips);
  }
}
