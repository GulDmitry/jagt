package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.git.ChangedFiles;
import dev.jagt.orchestrator.service.git.DiffReads;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** A task's changes since its base, as git reads them. */
@Service
@RequiredArgsConstructor
public class WorktreeDiffs {

  private static final int BUILD_CAPACITY = 256;

  private final WorktreeRepos repos;

  private final DiffReads diffReads;

  private final ChangedFiles changedFiles;

  private final RoundDiffs rounds;

  /**
   * Names the change itself, its whole diff however large: it stays the same when the work is
   * committed or pushed, and moves with any edit to it.
   */
  public String reviewKey(TaskState task) {
    StringBuilder key = new StringBuilder(BUILD_CAPACITY);
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      String fingerprint =
          repos.readOrFailure(
              task,
              repo,
              here -> diffReads.fingerprintSince(here.projectPath(), here.worktree(), here.base()),
              failure -> "jagt could not read it: " + failure);
      key.append("# ").append(repo.project()).append('\n').append(fingerprint).append('\n');
    }
    return Turn.digestOf(key.toString());
  }

  /** {@link RoundDiffs#diffRead} over the changes since the base alone. */
  public DiffRead diffRead(TaskState task) {
    return rounds.diffRead(task, Map.of());
  }

  /** {@link RoundDiffs#diffRead}'s text. */
  public String diff(TaskState task, Map<String, String> judged) {
    return rounds.diffRead(task, judged).text();
  }

  /** {@link RoundDiffs#heads}. */
  public Map<String, String> heads(TaskState task) {
    return rounds.heads(task);
  }

  /**
   * Each repository's commits and changed files since its base, each at most {@code maxLines}
   * lines.
   */
  public String history(TaskState task, int maxLines) {
    StringBuilder history = new StringBuilder(BUILD_CAPACITY);
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      history.append("# %s\n".formatted(repo.project()));
      try {
        String project = Objects.requireNonNull(repo.project());
        String base = task.ticket().baseBranchOr(repos.project(project).baseBranch());
        Path worktree = Path.of(repo.worktreePath());
        history
            .append("commits:\n")
            .append(
                QuotedDiff.capped(
                    diffReads.commitsSince(repos.projectPath(project), worktree, base), maxLines))
            .append("changed:\n")
            .append(
                QuotedDiff.capped(
                    diffReads.statSince(repos.projectPath(project), worktree, base), maxLines));
        repos.reportReadable(repo.worktreePath());
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        repos.reportUnreadable(repo.worktreePath(), e);
        history.append("jagt could not read it: ").append(e.getMessage()).append('\n');
      }
    }
    return history.toString();
  }

  /**
   * Each repository's changed paths since its base, by project; EMPTY where git could not answer
   * for one.
   */
  public Optional<Map<String, List<String>>> paths(TaskState task) {
    Map<String, List<String>> paths = new LinkedHashMap<>();
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      String project = Objects.requireNonNull(repo.project());
      try {
        String base = task.ticket().baseBranchOr(repos.project(project).baseBranch());
        paths.put(
            project,
            changedFiles.changedPaths(
                repos.projectPath(project), Path.of(repo.worktreePath()), base));
        repos.reportReadable(repo.worktreePath());
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        repos.reportUnreadable(repo.worktreePath(), e);
        return Optional.empty();
      }
    }
    return Optional.of(paths);
  }

  /** Every repository's {@link DiffReads#ownDiffId}; EMPTY where one cannot say. */
  public Optional<String> ownDiff(TaskState task) {
    StringBuilder id = new StringBuilder();
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      String project = Objects.requireNonNull(repo.project());
      try {
        String base = task.ticket().baseBranchOr(repos.project(project).baseBranch());
        Optional<String> own =
            diffReads.ownDiffId(repos.projectPath(project), Path.of(repo.worktreePath()), base);
        repos.reportReadable(repo.worktreePath());
        if (own.isEmpty()) {
          return Optional.empty();
        }
        id.append(own.get()).append(';');
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        repos.reportUnreadable(repo.worktreePath(), e);
        return Optional.empty();
      }
    }
    return Optional.of(id.toString());
  }

  /**
   * Lines the task added to every repository's agent files; EMPTY where git could not count them
   * for one.
   */
  public Optional<Integer> agentFileLinesAdded(TaskState task) {
    int added = 0;
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      try {
        added += agentLinesCutFromItsBase(task, repo);
        repos.reportReadable(repo.worktreePath());
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        repos.reportUnreadable(repo.worktreePath(), e);
        return Optional.empty();
      }
    }
    return Optional.of(added);
  }

  /**
   * A repository the ticket's base branch does not exist in was cut from its project's own base, so
   * its lines are counted against that.
   */
  private int agentLinesCutFromItsBase(TaskState task, TaskRepo repo) {
    String project = Objects.requireNonNull(repo.project());
    String own = repos.project(project).baseBranch();
    String ticketed = task.ticket().baseBranchOr(own);
    Path projectPath = repos.projectPath(project);
    Path worktree = Path.of(repo.worktreePath());
    try {
      return changedFiles.agentFileLinesAdded(projectPath, worktree, ticketed);
    } catch (Processes.CommandFailed missingBase) {
      if (ticketed.equals(own)) {
        throw missingBase;
      }
      return changedFiles.agentFileLinesAdded(projectPath, worktree, own);
    }
  }

  /** A task's diff text, and why a repository's could not be read; blank when all were. */
  public record DiffRead(String text, String failure) {}
}
