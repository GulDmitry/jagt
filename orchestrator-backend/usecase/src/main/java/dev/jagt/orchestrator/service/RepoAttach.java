package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** One more repository for a task already on the board. */
@Service
@RequiredArgsConstructor
public class RepoAttach {

  private final StateService stateService;
  private final TaskWorktreeGit worktreeGit;
  private final WorktreeSetup worktreeSetup;
  private final TaskBranchLookup branchLookup;
  private final NewTaskWorktrees worktrees;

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
    ProjectConfig project = TaskBranchLookup.configured(projectKey, config);
    NewTask request = attachRequest(task, taskId, projectKey);
    Optional<Path> standing =
        worktreeGit
            .queries()
            .worktreeOf(Path.of(project.path()).toAbsolutePath().normalize(), taskId);
    BranchStrategy strategy =
        standing.isPresent()
            ? BranchStrategy.RESUME
            : branchLookup.strategyForExisting(taskId, projectKey);
    NewRepo resolved =
        worktrees.resolveRepos(request, config, strategy).getFirst().besideTheSession();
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
      GitTrust addedTrust = worktrees.trust(List.of(added));
      stateService.reduce(
          taskId,
          (reducer, registered) ->
              trusted(
                  reducer,
                  reducer.repos().repoAttached(registered, added.registered()),
                  addedTrust));
    } catch (RuntimeException e) {
      // A worktree jagt did not cut holds work jagt never saw: it stays.
      if (standing.isEmpty()) {
        worktrees.unwind(request, List.of(added), List.of(added), strategy);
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
    return added == null ? task : reducer.repos().gitRepoJoined(task, added);
  }

  private List<NewRepo> held(TaskState task, ConfigFile config) {
    List<NewRepo> held = new ArrayList<>();
    for (TaskRepo repo : task.repos()) {
      ProjectConfig project =
          TaskBranchLookup.configured(Objects.requireNonNull(repo.project()), config);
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
}
