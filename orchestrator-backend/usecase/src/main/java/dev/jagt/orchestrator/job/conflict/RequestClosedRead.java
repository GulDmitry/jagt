package dev.jagt.orchestrator.job.conflict;

import dev.jagt.orchestrator.flow.deploy.ConflictEnding;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Reads the request of the repository a deploy was handed back on, and takes it out of the task
 * once the host closed it.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class RequestClosedRead implements ConflictRead {

  private final ReviewReader reviewReader;
  private final MergedRequests mergedRequests;
  private final StateService stateService;

  @Override
  public ConflictEnding ending() {
    return ConflictEnding.REQUEST_CLOSED;
  }

  @Override
  public Result read(String taskId, TaskState task) {
    return conflictedRepo(task)
        .filter(repo -> !toldGone(task, repo))
        .map(repo -> readRequest(taskId, repo))
        .orElseGet(Result::unchanged);
  }

  private static boolean toldGone(TaskState task, TaskRepo repo) {
    return task.round()
        .toldOrNone()
        .said(ToldOnce.Kind.REQUEST_GONE, Objects.requireNonNull(repo.mrUrl()));
  }

  private static Optional<TaskRepo> conflictedRepo(TaskState task) {
    return Optional.ofNullable(task.work().deployment())
        .flatMap(Deployment::conflictedTarget)
        .map(Deployment.Target::project)
        .flatMap(project ->
            task.repos().stream()
                .filter(repo -> project.equals(repo.project()) && repo.hasReviewRequest())
                .findFirst());
  }

  private void reportGone(String taskId, String request) {
    stateService.reduce(
        taskId, (reducer, task) -> reducer.gates().told(task, ToldOnce.Kind.REQUEST_GONE, request));
  }

  private Result readRequest(String taskId, TaskRepo repo) {
    try {
      boolean closed =
          reviewReader.read(taskId, Objects.requireNonNull(repo.mrUrl())).reading()
                  instanceof Reading.Read<ReviewFacts>(ReviewFacts facts)
              && facts.request().exists()
              && facts.request().closed();
      if (closed && !mergedRequests.hostSaidClosed(taskId, repo)) {
        reportGone(taskId, Objects.requireNonNull(repo.mrUrl()));
      }
      return Result.of(closed);
    } catch (AssistantUnavailable open) {
      log.atDebug()
          .setMessage("request of the conflicted repository not read")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", open.lastCause())
          .addKeyValue("effect", "read again in a minute")
          .log();
      return Result.unchanged();
    } catch (PortFailure failed) {
      log.atWarn()
          .setMessage("request of the conflicted repository not read")
          .addKeyValue("task", taskId)
          .addKeyValue("project", repo.project())
          .addKeyValue("cause", failed.toString())
          .addKeyValue("effect", "read again in a minute")
          .log();
      return Result.failed(Causes.of(failed));
    }
  }
}
