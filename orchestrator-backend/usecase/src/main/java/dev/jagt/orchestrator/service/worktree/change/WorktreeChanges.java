package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.git.TreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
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
    boolean anyChanged = false;
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      Optional<Boolean> read = uncommitted(repo);
      if (read.isEmpty()) {
        return Optional.empty();
      }
      anyChanged |= read.get();
    }
    return Optional.of(anyChanged);
  }

  private Optional<Boolean> uncommitted(TaskRepo repo) {
    try {
      return Optional.of(
          treeChanges.hasUncommittedChanges(
              WorktreeRepos.projectPath(configService, Objects.requireNonNull(repo.project())),
              Path.of(repo.worktreePath())));
    } catch (Processes.CommandFailed | IllegalArgumentException e) {
      WorktreeRepos.reportUnreadable(repo.worktreePath(), e);
      return Optional.empty();
    }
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
    Path worktree = Path.of(worktreePath);
    return carriedUnlessRead(
        worktreePath,
        () ->
            treeChanges.hasUncommittedChanges(
                    WorktreeRepos.projectPath(configService, project), worktree)
                || branchPosition.aheadOfTarget(
                    WorktreeRepos.projectPath(configService, project), worktree, targetBranch));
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
            branchPosition.unrecordedBase(
                WorktreeRepos.projectPath(configService, project),
                Path.of(worktreePath),
                targetBranch,
                ownBranch),
        Optional.empty());
  }

  private boolean carriedUnlessRead(String worktreePath, BooleanSupplier read) {
    return readOr(worktreePath, read::getAsBoolean, true);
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
   * Whether a request from this repository would carry anything: a commit its target lacks, or a
   * changed tracked file. An untracked file alone is the session's own. Throws where git cannot
   * answer.
   */
  public boolean holdsChange(String project, String worktreePath, String targetBranch) {
    Path worktree = Path.of(worktreePath);
    return treeChanges.hasTrackedChanges(
            WorktreeRepos.projectPath(configService, project), worktree)
        || branchPosition.aheadOfTarget(
            WorktreeRepos.projectPath(configService, project), worktree, targetBranch);
  }

  /**
   * Whether some repository holds work no ship has carried yet: uncommitted changes, or a HEAD its
   * remote branch lacks. A worktree git cannot answer for counts as holding it, as in {@link
   * #holdsWork}.
   */
  public boolean anythingNewToShip(TaskState task) {
    return WorktreeRepos.placed(task).stream().anyMatch(this::repoHasNewToShip);
  }

  private boolean repoHasNewToShip(TaskRepo repo) {
    Path worktree = Path.of(Objects.requireNonNull(repo.worktreePath()));
    Path project = WorktreeRepos.projectPath(configService, Objects.requireNonNull(repo.project()));
    try {
      return treeChanges.hasUncommittedChanges(project, worktree)
          || branchPosition.unpublished(project, worktree);
    } catch (Processes.CommandFailed | IllegalArgumentException e) {
      WorktreeRepos.reportUnreadable(repo.worktreePath(), e);
      return true;
    }
  }

  /**
   * The commit each request's branch last had pushed, one per repository; blank where the
   * repository cannot name every one.
   */
  public String pushedTips(TaskState task) {
    List<String> tips = new java.util.ArrayList<>();
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      if (!repo.hasReviewRequest()) {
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
