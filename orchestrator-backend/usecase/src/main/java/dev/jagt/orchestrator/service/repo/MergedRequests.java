package dev.jagt.orchestrator.service.repo;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.source.MergedRefresh;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.RepoChange;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.stereotype.Service;

/**
 * Which of a task's requests git finds merged into their target, kept on the task for the flow to
 * read.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MergedRequests implements MergedRefresh {

  private final StateService stateService;
  private final RequestLabelling labelling;
  private final BranchPosition branchPosition;
  private final OwedRequests owed;
  private final RepoDeparture departure;

  /**
   * Reads every request the host has not said merged, records what git says, merged or not, and
   * answers whether none is left to ship. A read git could not answer leaves the record as it is.
   */
  @Override
  public boolean refresh(String taskId) {
    TaskState task = stateService.task(taskId).orElse(null);
    if (task == null) {
      return false;
    }
    Generation readAt = Generation.of(Generation.Kind.ROUND, task);
    leaveWorkless(taskId, task);
    for (TaskRepo repo : task.repos()) {
      if (repo.hasReviewRequest() && !repo.wasHostMerged()) {
        mergedNow(taskId, task, repo)
            .filter(now -> now != repo.wasMerged())
            .ifPresent(now -> record(taskId, Objects.requireNonNull(repo.project()), now, readAt));
      }
    }
    return stateService
        .task(taskId)
        .map(taskState -> taskState.placement().requestsMerged())
        .orElse(false);
  }

  private void leaveWorkless(String taskId, TaskState task) {
    if (!task.placement().hasReviewRequest()) {
      return;
    }
    Map<String, RepoChange> changes = owed.changes(task);
    TaskRepo primary = task.placement().primary();
    if (!primary.hasReviewRequest() && !holdsWork(changes, primary)) {
      departure.yieldPrimary(taskId);
    }
    for (TaskRepo repo : task.repos()) {
      if (!repo.hasReviewRequest() && !holdsWork(changes, repo)) {
        departure.leaveWorkless(taskId, repo, "it holds no work");
      }
    }
  }

  /** A repository git cannot read counts as holding work: none is left on ignorance. */
  private static boolean holdsWork(Map<String, RepoChange> changes, TaskRepo repo) {
    return switch (changes.get(repo.project())) {
      case RepoChange.Read read -> read.holdsWork();
      case RepoChange.Unreadable unreadable -> true;
      case null -> throw new IllegalStateException("no snapshot of " + repo.project());
    };
  }

  /**
   * The host said {@code project}'s request is merged, which git cannot see for a squash or a
   * fast-forward; its word outlasts git's.
   */
  public void hostSaidMerged(String taskId, String project, Generation readAt) {
    boolean known =
        stateService
            .task(taskId)
            .map(task ->
                task.repos().stream()
                    .anyMatch(repo -> project.equals(repo.project()) && repo.wasHostMerged()))
            .orElse(true);
    if (!known) {
      stateService.reduce(
          taskId,
          (reducer, current) ->
              reducer
                  .turns()
                  .observed(current, readAt, seen -> reducer.hosts().mergedByHost(seen, project)));
      log.atInfo()
          .setMessage("request merged")
          .addKeyValue("task", taskId)
          .addKeyValue("project", project)
          .addKeyValue("by", "host")
          .log();
      labelMerged(taskId, project);
    }
  }

  private void labelMerged(String taskId, String project) {
    stateService.task(taskId).ifPresent(task -> labelling.merged(task, project));
  }

  /**
   * The host said {@code repo}'s request was closed unmerged: where the task holds other
   * repositories, it leaves the task and this answers true; the task's primary repository, alone or
   * not, and one already deployed stay, for the caller to refuse.
   */
  public boolean hostSaidClosed(String taskId, TaskRepo repo) {
    return departure.leave(taskId, repo, "its request was closed on the host");
  }

  private void record(String taskId, String project, boolean merged, Generation readAt) {
    stateService.reduce(
        taskId,
        (reducer, current) ->
            reducer
                .turns()
                .observed(
                    current, readAt, seen -> reducer.hosts().mergedByGit(seen, project, merged)));
    LoggingEventBuilder event =
        merged
            ? log.atInfo().setMessage("request merged")
            : log.atInfo().setMessage("request no longer merged");
    event
        .addKeyValue("task", taskId)
        .addKeyValue("project", project)
        .addKeyValue("by", "git")
        .log();
    if (merged) {
      labelMerged(taskId, project);
    }
  }

  private Optional<Boolean> mergedNow(String taskId, TaskState task, TaskRepo repo) {
    String project = Objects.requireNonNull(repo.project());
    try {
      return Optional.of(
          branchPosition.mergedIntoTarget(
              owed.projectPath(project),
              Path.of(Objects.requireNonNull(repo.worktreePath())),
              owed.targetOf(task, project)));
    } catch (Processes.CommandFailed | IllegalArgumentException e) {
      log.atWarn()
          .setMessage("merged read failed")
          .addKeyValue("task", taskId)
          .addKeyValue("project", project)
          .addKeyValue("cause", e.toString())
          .log();
      return Optional.empty();
    }
  }
}
