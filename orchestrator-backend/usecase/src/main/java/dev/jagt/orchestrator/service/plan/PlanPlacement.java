package dev.jagt.orchestrator.service.plan;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.plan.PlanRepositories;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NewTaskWorktrees;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.task.TaskArtifacts;
import dev.jagt.orchestrator.service.worktree.RetiredWorktrees;
import dev.jagt.orchestrator.service.worktree.WorktreeFiles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Gives a task that planned in a scratch folder the worktrees its approved plan names, and the
 * scratch folder goes.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PlanPlacement {

  private final StateService stateService;
  private final TaskArtifacts artifacts;
  private final ConfigService configService;
  private final NewTaskWorktrees worktrees;
  private final RetiredWorktrees retired;

  /** Whether the task was placed; false where it already holds a repository. */
  public boolean place(String taskId) {
    TaskState task =
        stateService
            .task(taskId)
            .filter(taskState -> taskState.placement().unplaced())
            .orElse(null);
    if (task == null) {
      return false;
    }
    List<String> keys =
        PlanRepositories.changedIn(artifacts.read(taskId, Artifact.PLAN.fileName()));
    if (keys.isEmpty()) {
      throw Refusal.byState(
          "plan.md names no `- [changed] <key>` under `## Repositories`, so no repository can be"
              + " cut.");
    }
    ConfigFile config = configService.load();
    NewTask request =
        NewTask.builder(taskId, keys.getFirst())
            .alsoIn(keys.subList(1, keys.size()))
            .baseBranch(task.ticket().baseBranch())
            .title(task.ticket().title())
            .ticketUrl(task.ticket().ticketUrl())
            .build();
    Path scratch = Path.of(task.placement().worktreePath());
    worktrees.place(request, config, repos -> register(taskId, task, scratch, repos));
    retired.remove(taskId, task.repos(), config.projects());
    log.atInfo()
        .setMessage("task placed")
        .addKeyValue("task", taskId)
        .addKeyValue("projects", keys)
        .log();
    return true;
  }

  private void register(String taskId, TaskState task, Path scratch, List<NewRepo> repos) {
    WorktreeFiles.copyFiles(scratch, repos.getFirst().worktreePath(), Artifact.fileNames());
    String override =
        task.ticket().baseBranch() == null || task.ticket().baseBranch().isBlank()
            ? null
            : repos.getFirst().baseBranch();
    List<TaskRepo> placed = repos.stream().map(NewRepo::registered).toList();
    GitTrust trust = worktrees.trust(repos);
    stateService.reduce(
        taskId,
        (reducer, current) -> {
          TaskState moved = reducer.repos().placed(current, placed, override);
          return trust == null ? moved : reducer.repos().gitTrusted(moved, trust);
        });
  }
}
