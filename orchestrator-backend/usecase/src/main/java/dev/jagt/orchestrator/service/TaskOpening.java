package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.plan.Unplaceable;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.launch.TaskName;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** What a new task is refused for, and the projects and strategies it opens on. */
@Service
@RequiredArgsConstructor
@Slf4j
class TaskOpening {

  private static final Pattern SAFE_KEY = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,63}");

  private final StateService stateService;
  private final TaskBranchLookup branchLookup;

  void requireOpenable(NewTask request, ConfigFile config) {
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

  /** A project key is a config key and a directory suffix, not a branch — it stays plain. */
  static void requireSafeProjectKey(String value) {
    if (value == null || !SAFE_KEY.matcher(value).matches()) {
      throw new IllegalArgumentException(
          "Argument 'projectKey' must match " + SAFE_KEY.pattern() + "; got: " + value);
    }
  }

  /** The named projects first, then each one's companions; a companion's own are not followed. */
  static NewTask withCompanions(NewTask request, ConfigFile config) {
    return request.withProjectKeys(
        Stream.concat(
                request.projectKeys().stream(),
                request.projectKeys().stream()
                    .map(config.projects()::get)
                    .filter(Objects::nonNull)
                    .flatMap(project -> project.companions().stream()))
            .toList());
  }

  /**
   * A base the human typed stays; else the first project's marker, if one of the ticket's labels
   * names it, is the base.
   */
  static NewTask withMarkedBase(NewTask request, ConfigFile config) {
    String key = request.projectKey();
    ProjectConfig project = key == null ? null : config.projects().get(key);
    if (project == null || (request.baseBranch() != null && !request.baseBranch().isBlank())) {
      return request;
    }
    String marked = project.baseByMarkerOf(request.labels());
    return marked == null ? request : request.withBaseBranch(marked);
  }

  Map<String, BranchStrategy> strategies(NewTask request, ConfigFile config) {
    Map<String, BranchStrategy> strategies = new LinkedHashMap<>();
    List<String> unplaceable = new ArrayList<>();
    for (String key : request.projectKeys()) {
      ProjectConfig project = config.projects().get(key);
      if (project == null) {
        unplaceable.add(key);
        continue;
      }
      BranchStrategy strategy = branchLookup.strategyForExisting(request.taskId(), key);
      String override = TaskBranchLookup.branchOverride(request.baseBranch(), project.gitRemote());
      if (override != null
          && !branchLookup.onOrigin(
              override, Path.of(project.path()).toAbsolutePath().normalize(), strategy)) {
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
}
