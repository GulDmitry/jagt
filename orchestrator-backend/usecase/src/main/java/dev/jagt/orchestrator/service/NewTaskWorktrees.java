package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.service.git.Teardown;
import dev.jagt.orchestrator.service.plan.Unplaceable;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.io.UncheckedIOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Refuses a new task before anything exists, then cuts every worktree it needs, or none. */
@Service
@RequiredArgsConstructor
@Slf4j
public class NewTaskWorktrees {

  private final TaskWorktreeGit worktreeGit;
  private final WorktreeSetup worktreeSetup;
  private final OrchestratorPaths paths;
  private final TaskBranchLookup branchLookup;
  private final TaskOpening taskOpening;

  /** What git obeys around the worktrees just cut, null where it could not be read. */
  public @Nullable GitTrust trust(List<NewRepo> repos) {
    try {
      return GitTrust.of(
          worktreeGit.reads().gitState(repos.stream().map(NewRepo::worktreePath).toList()));
    } catch (IllegalStateException | UncheckedIOException | InvalidPathException unreadable) {
      log.atWarn()
          .setMessage("git state unread")
          .addKeyValue("cause", unreadable.toString())
          .addKeyValue("effect", "trusted at the first check")
          .log();
      return null;
    }
  }

  /** Every repository of {@code request}, each worktree cut; a refusal comes before anything is. */
  public List<NewRepo> cut(NewTask request, ConfigFile config, BranchStrategy strategy) {
    taskOpening.requireOpenable(request, config);
    List<NewRepo> repos =
        resolveRepos(TaskOpening.withCompanions(request, config), config, strategy);
    cutWorktrees(request, repos, strategy);
    return repos;
  }

  /**
   * Every repository of {@code request} cut, each on the strategy its own ticket branch calls for,
   * then {@code registration} run; a failure in either unwinds every cut. A key the configuration
   * lacks, or a typed base branch its origin lacks, cuts nothing and throws {@link Unplaceable}.
   */
  public List<NewRepo> place(
      NewTask request, ConfigFile config, Consumer<List<NewRepo>> registration) {
    Map<String, BranchStrategy> strategies =
        taskOpening.strategies(TaskOpening.withCompanions(request, config), config);
    List<NewRepo> repos = new ArrayList<>();
    strategies.forEach((key, strategy) -> {
      NewRepo resolved =
          resolveRepos(
                  NewTask.builder(request.taskId(), key).baseBranch(request.baseBranch()).build(),
                  config,
                  strategy)
              .getFirst();
      repos.add(repos.isEmpty() ? resolved : resolved.besideTheSession());
    });
    List<NewRepo> cut = new ArrayList<>();
    boolean placed = false;
    try {
      for (NewRepo repo : repos) {
        cutOne(request, repo, Objects.requireNonNull(strategies.get(repo.project())));
        cut.add(repo);
        worktreeSetup.fill(request, repo, repos);
        worktreeSetup.setUp(request, repo);
      }
      registration.accept(repos);
      placed = true;
    } finally {
      if (!placed) {
        cut.forEach(repo ->
            unwind(
                request,
                List.of(repo),
                List.of(repo),
                Objects.requireNonNull(strategies.get(repo.project()))));
      }
    }
    return repos;
  }

  /** The folder a task with no repository plans in; the same refusals come before it exists. */
  public Path scratch(NewTask request, ConfigFile config) {
    taskOpening.requireOpenable(request, config);
    return worktreeSetup.scratch(request);
  }

  List<NewRepo> resolveRepos(NewTask request, ConfigFile config, BranchStrategy strategy) {
    List<NewRepo> repos = new ArrayList<>();
    for (String projectKey : request.projectKeys()) {
      TaskOpening.requireSafeProjectKey(projectKey);
      ProjectConfig project = TaskBranchLookup.configured(projectKey, config);
      Path projectPath = Path.of(project.path()).toAbsolutePath().normalize();
      String override = TaskBranchLookup.branchOverride(request.baseBranch(), project.gitRemote());
      if (override != null) {
        branchLookup.requireOnOrigin(override, projectKey, projectPath, strategy);
      }
      repos.add(
          new NewRepo(
              projectKey,
              project,
              projectPath,
              paths.worktree(projectKey, request.taskId()),
              worktreeGit.reads().gitCommonDir(projectPath),
              override != null ? override : project.baseBranch(),
              worktreeGit.reads().remoteUrl(projectPath),
              repos.isEmpty()));
    }
    if (repos.isEmpty()) {
      throw new IllegalArgumentException("A task needs at least one project");
    }
    return List.copyOf(repos);
  }

  /**
   * A half-created task burns its id: the branch and directory exist while nothing is registered,
   * so a retry hits "branch already exists". A failure anywhere therefore unwinds every repository
   * already cut.
   */
  private void cutWorktrees(NewTask request, List<NewRepo> repos, BranchStrategy strategy) {
    List<NewRepo> cut = new ArrayList<>();
    boolean allCut = false;
    try {
      for (NewRepo repo : repos) {
        cutOne(request, repo, strategy);
        cut.add(repo);
        worktreeSetup.fill(request, repo, repos);
      }
      allCut = true;
    } finally {
      if (!allCut) {
        unwind(request, cut, repos, strategy);
      }
    }
  }

  /**
   * A directory a prior run left at the worktree's path ends what it began before it is cleared.
   */
  void cutOne(NewTask request, NewRepo repo, BranchStrategy strategy) {
    worktreeGit
        .disposal()
        .teardownLeftover(
            Teardown.of(repo.project(), request.taskId(), repo.config()), repo.worktreePath());
    worktreeGit
        .creation()
        .createWorktree(
            repo.projectPath(), repo.worktreePath(), request.taskId(), repo.baseBranch(), strategy);
  }

  /** The project's setup in every worktree {@link #cut} made. */
  public void setUp(NewTask request, List<NewRepo> repos) {
    repos.forEach(repo -> worktreeSetup.setUp(request, repo));
  }

  /** Every worktree {@link #cut} made goes again, for a task whose registration failed after it. */
  public void uncut(NewTask request, List<NewRepo> repos, BranchStrategy strategy) {
    unwind(request, repos, repos, strategy);
  }

  void unwind(NewTask request, List<NewRepo> cut, List<NewRepo> repos, BranchStrategy strategy) {
    // The branch goes with the worktree only where THIS call created it: a resumed task's branch
    // was
    // already there with the human's commits.
    String branchToDelete = strategy == BranchStrategy.RESUME ? null : request.taskId();
    cut.forEach(repo ->
        worktreeGit
            .disposal()
            .removeWorktree(
                repo.projectPath(),
                repo.worktreePath(),
                branchToDelete,
                Teardown.of(repo.project(), request.taskId(), repo.config())));
    // A resumed branch survives, so the repository jagt detached to free it must go back.
    if (branchToDelete == null) {
      repos.forEach(repo -> worktreeGit.freeing().reattach(repo.projectPath(), request.taskId()));
    }
  }
}
