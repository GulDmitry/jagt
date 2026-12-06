package dev.jagt.orchestrator.service.worktree;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.git.ChangedFiles;
import dev.jagt.orchestrator.service.git.DiffReads;
import dev.jagt.orchestrator.service.git.TreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Whether a task's worktrees hold work. A round's own account of itself is a claim; this is the
 * measurement jagt can take instead of believing it.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorktreeChanges {

  private static final int MAX_QUOTED = 100_000;
  private static final int BUILD_CAPACITY = 256;

  private final ConfigService configService;
  private final TreeChanges treeChanges;
  private final BranchPosition branchPosition;
  private final DiffReads diffReads;
  private final ChangedFiles changedFiles;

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
    for (TaskRepo repo : placed(task)) {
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
              projectPath(Objects.requireNonNull(repo.project())), Path.of(repo.worktreePath())));
    } catch (Processes.CommandFailed | IllegalArgumentException e) {
      reportUnreadable(repo.worktreePath(), e);
      return Optional.empty();
    }
  }

  /** Every repository's {@link TreeChanges#treeState}; EMPTY where git could not answer for one. */
  public Optional<String> state(TaskState task) {
    StringBuilder state = new StringBuilder();
    for (TaskRepo repo : placed(task)) {
      try {
        state
            .append(
                treeChanges.treeState(
                    projectPath(Objects.requireNonNull(repo.project())),
                    Path.of(repo.worktreePath())))
            .append(';');
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        reportUnreadable(repo.worktreePath(), e);
        return Optional.empty();
      }
    }
    return Optional.of(state.toString());
  }

  /**
   * Names the change itself: it stays the same when the work is committed or pushed, and moves with
   * any edit to it.
   */
  public String reviewKey(TaskState task) {
    return Turn.digestOf(diff(task));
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
            treeChanges.hasUncommittedChanges(projectPath(project), worktree)
                || branchPosition.aheadOfTarget(projectPath(project), worktree, targetBranch));
  }

  private boolean carriedUnlessRead(String worktreePath, BooleanSupplier read) {
    try {
      return read.getAsBoolean();
    } catch (Processes.CommandFailed | IllegalArgumentException e) {
      reportUnreadable(worktreePath, e);
      return true;
    }
  }

  /**
   * Whether a request from this repository would carry anything: a commit its target lacks, or a
   * changed tracked file. An untracked file alone is the session's own. Throws where git cannot
   * answer.
   */
  public boolean holdsChange(String project, String worktreePath, String targetBranch) {
    Path worktree = Path.of(worktreePath);
    return treeChanges.hasTrackedChanges(projectPath(project), worktree)
        || branchPosition.aheadOfTarget(projectPath(project), worktree, targetBranch);
  }

  /**
   * Whether some repository holds work no ship has carried yet: uncommitted changes, or a HEAD its
   * remote branch lacks. A worktree git cannot answer for counts as holding it, as in {@link
   * #holdsWork}.
   */
  public boolean anythingNewToShip(TaskState task) {
    return placed(task).stream().anyMatch(this::repoHasNewToShip);
  }

  private boolean repoHasNewToShip(TaskRepo repo) {
    Path worktree = Path.of(Objects.requireNonNull(repo.worktreePath()));
    Path project = projectPath(Objects.requireNonNull(repo.project()));
    try {
      return treeChanges.hasUncommittedChanges(project, worktree)
          || branchPosition.unpublished(project, worktree);
    } catch (Processes.CommandFailed | IllegalArgumentException e) {
      reportUnreadable(repo.worktreePath(), e);
      return true;
    }
  }

  /**
   * The commit each request's branch last had pushed, one per repository; blank where the
   * repository cannot name every one.
   */
  public String pushedTips(TaskState task) {
    List<String> tips = new java.util.ArrayList<>();
    for (TaskRepo repo : placed(task)) {
      if (!repo.hasReviewRequest()) {
        continue;
      }
      String project = Objects.requireNonNull(repo.project());
      Optional<String> tip = Optional.empty();
      try {
        tip =
            branchPosition.pushedTip(
                projectPath(project), Path.of(Objects.requireNonNull(repo.worktreePath())));
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        reportUnreadable(repo.worktreePath(), e);
      }
      if (tip.isEmpty()) {
        return "";
      }
      tips.add(project + "=" + tip.get());
    }
    return String.join(",", tips);
  }

  /**
   * A task cut from a parent feature branch merges back into it, not into that repository's
   * configured base.
   */
  public static String targetBranch(TaskState task, ProjectConfig project) {
    return project.gitRemote().branchOf(task.ticket().baseBranchOr(project.baseBranch()));
  }

  /**
   * Each repository's changes since its base, or why they could not be read; blank past what a
   * prompt quotes.
   */
  public String diff(TaskState task) {
    return diffRead(task).text();
  }

  public DiffRead diffRead(TaskState task) {
    StringBuilder diff = new StringBuilder(BUILD_CAPACITY);
    List<String> failures = new ArrayList<>();
    for (TaskRepo repo : placed(task)) {
      diff.append("# ").append(repo.project()).append('\n');
      try {
        String base =
            task.ticket()
                .baseBranchOr(
                    configService.project(Objects.requireNonNull(repo.project())).baseBranch());
        diff.append(
            diffReads.changesSince(
                projectPath(Objects.requireNonNull(repo.project())),
                Path.of(repo.worktreePath()),
                base));
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        reportUnreadable(repo.worktreePath(), e);
        diff.append("jagt could not read it: ").append(e.getMessage()).append('\n');
        failures.add(String.valueOf(e.getMessage()));
      }
    }
    return new DiffRead(
        diff.length() > MAX_QUOTED ? "" : diff.toString(), String.join("; ", failures));
  }

  /**
   * Each repository's commits and changed files since its base, each at most {@code maxLines}
   * lines.
   */
  public String history(TaskState task, int maxLines) {
    StringBuilder history = new StringBuilder(BUILD_CAPACITY);
    for (TaskRepo repo : placed(task)) {
      history.append(heading(repo));
      try {
        String project = Objects.requireNonNull(repo.project());
        String base = task.ticket().baseBranchOr(configService.project(project).baseBranch());
        Path worktree = Path.of(repo.worktreePath());
        history
            .append("commits:\n")
            .append(capped(diffReads.commitsSince(projectPath(project), worktree, base), maxLines))
            .append("changed:\n")
            .append(capped(diffReads.statSince(projectPath(project), worktree, base), maxLines));
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        reportUnreadable(repo.worktreePath(), e);
        history.append("jagt could not read it: ").append(e.getMessage()).append('\n');
      }
    }
    return history.toString();
  }

  private static String heading(TaskRepo repo) {
    return "# " + repo.project() + "\n";
  }

  private static String capped(String lines, int maxLines) {
    List<String> all = lines.lines().toList();
    String kept =
        all.stream().limit(maxLines).collect(java.util.stream.Collectors.joining("\n", "", "\n"));
    return all.size() > maxLines
        ? kept + "... " + (all.size() - maxLines) + " more lines\n"
        : all.isEmpty() ? "(none)\n" : kept;
  }

  /**
   * Each repository's changed paths since its base, by project; EMPTY where git could not answer
   * for one.
   */
  public Optional<Map<String, List<String>>> paths(TaskState task) {
    Map<String, List<String>> paths = new LinkedHashMap<>();
    for (TaskRepo repo : placed(task)) {
      String project = Objects.requireNonNull(repo.project());
      try {
        String base = task.ticket().baseBranchOr(configService.project(project).baseBranch());
        paths.put(
            project,
            changedFiles.changedPaths(projectPath(project), Path.of(repo.worktreePath()), base));
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        reportUnreadable(repo.worktreePath(), e);
        return Optional.empty();
      }
    }
    return Optional.of(paths);
  }

  /** Every repository's {@link DiffReads#ownDiffId}; EMPTY where one cannot say. */
  public Optional<String> ownDiff(TaskState task) {
    StringBuilder id = new StringBuilder();
    for (TaskRepo repo : placed(task)) {
      String project = Objects.requireNonNull(repo.project());
      try {
        String base = task.ticket().baseBranchOr(configService.project(project).baseBranch());
        Optional<String> own =
            diffReads.ownDiffId(projectPath(project), Path.of(repo.worktreePath()), base);
        if (own.isEmpty()) {
          return Optional.empty();
        }
        id.append(own.get()).append(';');
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        reportUnreadable(repo.worktreePath(), e);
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
    for (TaskRepo repo : placed(task)) {
      try {
        String base =
            task.ticket()
                .baseBranchOr(
                    configService.project(Objects.requireNonNull(repo.project())).baseBranch());
        added +=
            changedFiles.agentFileLinesAdded(
                projectPath(Objects.requireNonNull(repo.project())),
                Path.of(repo.worktreePath()),
                base);
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        reportUnreadable(repo.worktreePath(), e);
        return Optional.empty();
      }
    }
    return Optional.of(added);
  }

  /** A task still planning in its scratch folder has no repository to measure. */
  private static List<TaskRepo> placed(TaskState task) {
    return task.repos().stream().filter(repo -> repo.project() != null).toList();
  }

  private Path projectPath(String project) {
    return Path.of(configService.project(project).path()).toAbsolutePath().normalize();
  }

  private void reportUnreadable(@Nullable String worktreePath, RuntimeException cause) {
    log.atWarn()
        .setMessage("worktree read failed")
        .addKeyValue("path", worktreePath)
        .addKeyValue("cause", cause.toString())
        .log();
  }

  /** A task's diff text, and why a repository's could not be read; blank when all were. */
  public record DiffRead(String text, String failure) {}
}
