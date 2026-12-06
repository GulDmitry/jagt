package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.service.plan.Unplaceable;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.launch.TaskName;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.Remote;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.UncheckedIOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Refuses a new task before anything exists, then cuts every worktree it needs, or none. */
@Service
@RequiredArgsConstructor
@Slf4j
public class NewTaskWorktrees {

  private static final Pattern SAFE_KEY = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,63}");

  /** Past this many tasks opening on the same words, the words are the problem. */
  private static final int MAX_SAME_NAME = 20;

  private final ConfigService configService;
  private final StateService stateService;
  private final TaskWorktreeGit worktreeGit;
  private final WorktreeSetup worktreeSetup;
  private final OrchestratorPaths paths;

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
    requireOpenable(request, config);
    List<NewRepo> repos = resolveRepos(withCompanions(request, config), config, strategy);
    cutWorktrees(request, repos, strategy);
    return repos;
  }

  /**
   * Every repository of {@code request} cut, each on the strategy its own ticket branch calls for,
   * then {@code registration} run; a failure in either unwinds every cut. A key the configuration
   * lacks, or a typed base branch its origin lacks, cuts nothing and throws {@link Unplaceable}.
   */
  // compensates whatever failed, then rethrows it unchanged
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  public List<NewRepo> place(
      NewTask request, ConfigFile config, Consumer<List<NewRepo>> registration) {
    Map<String, BranchStrategy> strategies = strategies(withCompanions(request, config), config);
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
    try {
      for (NewRepo repo : repos) {
        worktreeGit
            .creation()
            .createWorktree(
                repo.projectPath(),
                repo.worktreePath(),
                request.taskId(),
                repo.baseBranch(),
                Objects.requireNonNull(strategies.get(repo.project())));
        cut.add(repo);
        worktreeSetup.fill(request, repo, repos);
        worktreeSetup.setUp(request, repo);
      }
      registration.accept(repos);
    } catch (RuntimeException e) {
      cut.forEach(repo ->
          unwind(
              request,
              List.of(repo),
              List.of(repo),
              Objects.requireNonNull(strategies.get(repo.project()))));
      throw e;
    }
    return repos;
  }

  /** The named projects first, then each one's companions; a companion's own are not followed. */
  private static NewTask withCompanions(NewTask request, ConfigFile config) {
    return request.withProjectKeys(
        Stream.concat(
                request.projectKeys().stream(),
                request.projectKeys().stream()
                    .map(config.projects()::get)
                    .filter(Objects::nonNull)
                    .flatMap(project -> project.companions().stream()))
            .toList());
  }

  private Map<String, BranchStrategy> strategies(NewTask request, ConfigFile config) {
    Map<String, BranchStrategy> strategies = new LinkedHashMap<>();
    List<String> unplaceable = new ArrayList<>();
    for (String key : request.projectKeys()) {
      ProjectConfig project = config.projects().get(key);
      if (project == null) {
        unplaceable.add(key);
        continue;
      }
      BranchStrategy strategy = strategyForExisting(request.taskId(), key);
      String override = branchOverride(request.baseBranch(), project.gitRemote());
      if (override != null
          && !onOrigin(override, Path.of(project.path()).toAbsolutePath().normalize(), strategy)) {
        unplaceable.add(key);
      }
      strategies.put(key, strategy);
    }
    if (!unplaceable.isEmpty()) {
      log.atInfo()
          .setMessage("task not placed")
          .addKeyValue("task", request.taskId())
          .addKeyValue("projects", unplaceable)
          .addKeyValue("cause", "not configured or lacking the base branch")
          .addKeyValue("effect", "nothing cut, the human is asked")
          .log();
      throw new Unplaceable(unplaceable, config.projects().keySet());
    }
    return strategies;
  }

  /** The folder a task with no repository plans in; the same refusals come before it exists. */
  public Path scratch(NewTask request, ConfigFile config) {
    requireOpenable(request, config);
    return worktreeSetup.scratch(request);
  }

  private void requireOpenable(NewTask request, ConfigFile config) {
    String taskId = request.taskId();
    TaskName.require(taskId, "taskId");
    requireOwnBranch(taskId, request.baseBranch(), config);
    int maxTasks = config.maxTasksOrDefault();
    if (stateService.tasks().size() >= maxTasks) {
      throw Refusal.byState(
          maxTasks
              + " tasks are already open, which is the limit —"
              + " finish one with `done` before starting another.");
    }
    if (stateService.task(taskId).isPresent()) {
      throw Refusal.byState(
          "Task "
              + taskId
              + " is already on the board. Open its tab to resume it,"
              + " or press done on it to start over.");
    }
    // Two branches flatten to one directory, and cutting the second clears the first as a stale
    // worktree.
    stateService.tasks().keySet().stream()
        .filter(registered -> TaskName.slug(registered).equals(TaskName.slug(taskId)))
        .findFirst()
        .ifPresent(registered -> refuseSharedDirectory(registered, taskId));
  }

  private void refuseSharedDirectory(String registered, String taskId) {
    throw Refusal.byState(
        "Task "
            + taskId
            + " and "
            + registered
            + " both become"
            + " the directory "
            + TaskName.slug(taskId)
            + ". Retire "
            + registered
            + " first, or take a different branch.");
  }

  private List<NewRepo> resolveRepos(NewTask request, ConfigFile config, BranchStrategy strategy) {
    List<NewRepo> repos = new ArrayList<>();
    for (String projectKey : request.projectKeys()) {
      requireSafeProjectKey(projectKey);
      ProjectConfig project = configured(projectKey, config);
      Path projectPath = Path.of(project.path()).toAbsolutePath().normalize();
      String override = branchOverride(request.baseBranch(), project.gitRemote());
      if (override != null) {
        requireOnOrigin(override, projectKey, projectPath, strategy);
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

  private static ProjectConfig configured(String projectKey, ConfigFile config) {
    ProjectConfig project = config.projects().get(projectKey);
    if (project == null) {
      throw new IllegalArgumentException(
          "Unknown project '" + projectKey + "'. Known projects: " + config.projects().keySet());
    }
    return project;
  }

  private static void requireNotHeld(List<NewRepo> held, String taskId, String projectKey) {
    if (held.stream().anyMatch(repo -> repo.project().equals(projectKey))) {
      throw Refusal.byState("Task " + taskId + " already works in " + projectKey);
    }
  }

  private static NewTask attachRequest(TaskState task, String taskId, String projectKey) {
    return NewTask.builder(taskId, projectKey)
        .mode(task.gate().planGate() == PlanGate.REQUIRED ? "plan" : null)
        .baseBranch(task.ticket().baseBranch())
        .build();
  }

  /**
   * One more repository for a registered task, cut as creation cuts them and registered after the
   * others. Every worktree's briefing and sandbox are written again for the new set; a failure
   * leaves nothing of it.
   */
  // compensates whatever failed, then rethrows it unchanged
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  public NewRepo attach(String taskId, String projectKey, ConfigFile config) {
    TaskState task = stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
    List<NewRepo> held = held(task, config);
    requireNotHeld(held, taskId, projectKey);
    ProjectConfig project = configured(projectKey, config);
    NewTask request = attachRequest(task, taskId, projectKey);
    Optional<Path> standing =
        worktreeGit
            .queries()
            .worktreeOf(Path.of(project.path()).toAbsolutePath().normalize(), taskId);
    BranchStrategy strategy =
        standing.isPresent() ? BranchStrategy.RESUME : strategyForExisting(taskId, projectKey);
    NewRepo resolved = resolveRepos(request, config, strategy).getFirst().besideTheSession();
    NewRepo added = standing.map(resolved::at).orElse(resolved);
    if (standing.isEmpty()) {
      worktreeGit
          .creation()
          .createWorktree(
              added.projectPath(), added.worktreePath(), taskId, added.baseBranch(), strategy);
    }
    try {
      worktreeSetup.attach(request, added, Stream.concat(held.stream(), Stream.of(added)).toList());
      if (standing.isEmpty()) {
        worktreeSetup.setUp(request, added);
      }
      GitTrust addedTrust = trust(List.of(added));
      stateService.reduce(
          taskId,
          (reducer, registered) ->
              trusted(reducer, reducer.repoAttached(registered, added.registered()), addedTrust));
    } catch (RuntimeException e) {
      // A worktree jagt did not cut holds work jagt never saw: it stays.
      if (standing.isEmpty()) {
        unwind(request, List.of(added), List.of(added), strategy);
      }
      throw e;
    }
    return added;
  }

  /**
   * A task trusted at its first check stays so; else the added repository joins what was trusted as
   * it stood.
   */
  private static TaskState trusted(TaskReducer reducer, TaskState task, @Nullable GitTrust added) {
    return added == null ? task : reducer.gitRepoJoined(task, added);
  }

  private List<NewRepo> held(TaskState task, ConfigFile config) {
    List<NewRepo> held = new ArrayList<>();
    for (TaskRepo repo : task.repos()) {
      ProjectConfig project = configured(Objects.requireNonNull(repo.project()), config);
      Path projectPath = Path.of(project.path()).toAbsolutePath().normalize();
      String remote =
          repo.remoteUrl() == null ? worktreeGit.reads().remoteUrl(projectPath) : repo.remoteUrl();
      held.add(
          new NewRepo(
              repo.project(),
              project,
              projectPath,
              Path.of(Objects.requireNonNull(repo.worktreePath())),
              worktreeGit.reads().gitCommonDir(projectPath),
              task.ticket().baseBranchOr(project.baseBranch()),
              remote,
              held.isEmpty()));
    }
    return held;
  }

  /**
   * A half-created task burns its id: the branch and directory exist while nothing is registered,
   * so a retry hits "branch already exists". A failure anywhere therefore unwinds every repository
   * already cut.
   */
  // compensates whatever failed, then rethrows it unchanged
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private void cutWorktrees(NewTask request, List<NewRepo> repos, BranchStrategy strategy) {
    List<NewRepo> cut = new ArrayList<>();
    try {
      for (NewRepo repo : repos) {
        worktreeGit
            .creation()
            .createWorktree(
                repo.projectPath(),
                repo.worktreePath(),
                request.taskId(),
                repo.baseBranch(),
                strategy);
        cut.add(repo);
        worktreeSetup.fill(request, repo, repos);
      }
    } catch (RuntimeException e) {
      unwind(request, cut, repos, strategy);
      throw e;
    }
  }

  /** The project's setup in every worktree {@link #cut} made. */
  public void setUp(NewTask request, List<NewRepo> repos) {
    repos.forEach(repo -> worktreeSetup.setUp(request, repo));
  }

  /** Every worktree {@link #cut} made goes again, for a task whose registration failed after it. */
  public void uncut(NewTask request, List<NewRepo> repos, BranchStrategy strategy) {
    unwind(request, repos, repos, strategy);
  }

  private void unwind(
      NewTask request, List<NewRepo> cut, List<NewRepo> repos, BranchStrategy strategy) {
    // The branch goes with the worktree only where THIS call created it: a resumed task's branch
    // was
    // already there with the human's commits.
    String branchToDelete = strategy == BranchStrategy.RESUME ? null : request.taskId();
    cut.forEach(repo ->
        worktreeGit
            .disposal()
            .removeWorktree(repo.projectPath(), repo.worktreePath(), branchToDelete));
    // A resumed branch survives, so the repository jagt detached to free it must go back.
    if (branchToDelete == null) {
      repos.forEach(repo -> worktreeGit.freeing().reattach(repo.projectPath(), request.taskId()));
    }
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

  /** A task's branch is rebased and force-pushed, so it must not be one other work lands on. */
  private static void requireOwnBranch(
      String taskId, @Nullable String baseOverride, ConfigFile config) {
    String task = Remote.ORIGIN.branchOf(taskId);
    Stream.concat(
            config.projects().values().stream()
                .flatMap(project ->
                    Stream.of(
                        project.baseBranchName(),
                        project.gitRemote().branchOf(project.deployBranch()))),
            Stream.of(Remote.ORIGIN.branchOf(baseOverride)))
        .filter(task::equalsIgnoreCase)
        .findFirst()
        .ifPresent(shared -> {
          throw new IllegalArgumentException(
              "Task "
                  + taskId
                  + " would be the shared branch "
                  + shared
                  + ", which a task rebases and pushes. Name the task after a branch of its"
                  + " own.");
        });
  }

  /**
   * Checked against the REMOTE before anything is created: the worktree is cut from {@code
   * origin/<base>}, so a typo would otherwise surface as a raw git failure after the branch and
   * directory exist.
   */
  private void requireOnOrigin(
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
  private boolean onOrigin(String branch, Path projectPath, BranchStrategy strategy) {
    return strategy == BranchStrategy.RESUME
        || worktreeGit.queries().remoteBranchExists(projectPath, branch);
  }

  /** A project key is a config key and a directory suffix, not a branch — it stays plain. */
  private static void requireSafeProjectKey(String value) {
    if (value == null || !SAFE_KEY.matcher(value).matches()) {
      throw new IllegalArgumentException(
          "Argument 'projectKey' must match " + SAFE_KEY.pattern() + "; got: " + value);
    }
  }
}
