package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.task.launch.TaskName;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** The branches a task's name and base resolve to, in the repositories configured for it. */
@Service
@RequiredArgsConstructor
public class TaskBranchLookup {

  /** Past this many tasks opening on the same words, the words are the problem. */
  private static final int MAX_SAME_NAME = 20;

  private final ConfigService configService;
  private final StateService stateService;
  private final TaskWorktreeGit worktreeGit;

  /**
   * An empty {@code projectKeys} asks every configured project — what a task with no project named
   * yet needs.
   */
  public @Nullable String existingBranchProject(
      String taskId, @Nullable Collection<String> projectKeys) {
    ConfigFile config = configService.load();
    Collection<String> keys =
        projectKeys == null || projectKeys.isEmpty() ? config.projects().keySet() : projectKeys;
    return keys.stream()
        .filter(config.projects()::containsKey)
        .filter(k ->
            worktreeGit
                .queries()
                .branchExists(
                    Path.of(Objects.requireNonNull(config.projects().get(k)).path())
                        .toAbsolutePath()
                        .normalize(),
                    taskId))
        .findFirst()
        .orElse(null);
  }

  /**
   * Nobody stands at intake to choose, and neither answer here loses work: the branch's own commits
   * resume.
   */
  public BranchStrategy strategyForExisting(String taskId, String projectKey) {
    ProjectConfig project = Objects.requireNonNull(configService.load().projects().get(projectKey));
    Path path = Path.of(project.path()).toAbsolutePath().normalize();
    if (!worktreeGit.queries().branchExists(path, taskId)) {
      return BranchStrategy.FRESH;
    }
    return worktreeGit.queries().holdsOwnCommits(path, taskId, project.baseBranch())
        ? BranchStrategy.RESUME
        : BranchStrategy.RECREATE;
  }

  /**
   * {@code base}, or the first {@code base-2}, {@code base-3}… no task and no branch has taken. The
   * human did not choose this name, so a collision is stepped over rather than refused back at
   * them.
   */
  public String freeTaskName(String base, List<String> projectKeys) {
    for (int suffix = 1; suffix <= MAX_SAME_NAME; suffix++) {
      String candidate = suffix == 1 ? base : base + "-" + suffix;
      if (!taken(candidate, projectKeys)) {
        return candidate;
      }
    }
    throw Refusal.byState(
        MAX_SAME_NAME
            + " tasks are already called '"
            + base
            + "' — open the line with different words");
  }

  private boolean taken(String name, List<String> projectKeys) {
    return stateService.tasks().keySet().stream()
            .anyMatch(registered -> TaskName.slug(registered).equals(TaskName.slug(name)))
        || existingBranchProject(name, projectKeys) != null;
  }

  static @Nullable String branchOverride(@Nullable String requested, Remote remote) {
    if (requested == null || requested.isBlank()) {
      return null;
    }
    String branch = remote.branchOf(requested);
    String unusable = TaskName.unusableReason(branch);
    if (unusable != null) {
      throw new IllegalArgumentException(
          "Base branch '" + branch + "' is not a branch name: " + unusable);
    }
    return branch;
  }

  static ProjectConfig configured(String projectKey, ConfigFile config) {
    ProjectConfig project = config.projects().get(projectKey);
    if (project == null) {
      throw new IllegalArgumentException(
          "Unknown project '" + projectKey + "'. Known projects: " + config.projects().keySet());
    }
    return project;
  }

  /**
   * Checked against the REMOTE before anything is created: the worktree is cut from {@code
   * origin/<base>}, so a typo would otherwise surface as a raw git failure after the branch and
   * directory exist.
   */
  void requireOnOrigin(
      String branch, String projectKey, Path projectPath, BranchStrategy strategy) {
    if (!onOrigin(branch, projectPath, strategy)) {
      throw Refusal.byState(
          "Base branch '"
              + branch
              + "' does not exist on "
              + projectKey
              + "'s origin — the worktree is cut from origin/"
              + branch
              + ", so check the"
              + " name (or push it there first).");
    }
  }

  /**
   * A RESUMED task is not cut from anything: the branch is only remembered as its review target.
   */
  boolean onOrigin(String branch, Path projectPath, BranchStrategy strategy) {
    return strategy == BranchStrategy.RESUME
        || worktreeGit.queries().remoteBranchExists(projectPath, branch);
  }
}
