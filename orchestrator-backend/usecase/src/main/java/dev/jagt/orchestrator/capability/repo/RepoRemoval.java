package dev.jagt.orchestrator.capability.repo;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.repo.RepoDeparture;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
class RepoRemoval {

  private final StateService stateService;
  private final CodeHost codeHost;
  private final RepoDeparture departure;

  /** Refuses a project the task does not hold, its primary repository and one already deployed. */
  void vet(String taskId, TaskState task, String project) {
    if (task.placement().repo(project).isEmpty()) {
      throw Refusal.byState("Task " + taskId + " does not work in " + project);
    }
    if (project.equals(task.project())) {
      throw Refusal.byState(project + " is the primary repository of " + taskId + " and stays");
    }
    if (task.work().landedIn(project)) {
      throw Refusal.byState(project + " is deployed on " + taskId + ": revert first");
    }
  }

  /**
   * Closes the repository's open request, then takes it out of the task; a close that fails leaves
   * it on the task.
   */
  String remove(String taskId, String project) {
    TaskState task = stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
    TaskRepo repo =
        task.placement()
            .repo(project)
            .orElseThrow(() -> Refusal.byState("Task " + taskId + " does not work in " + project));
    String request = repo.mrUrl();
    boolean closed = false;
    if (request != null && repo.hasReviewRequest() && !repo.wasMerged()) {
      close(taskId, project, repo.remoteUrl(), request);
      closed = true;
    }
    departure.leave(taskId, repo, "you removed it");
    return "remove-repo "
        + taskId
        + ": "
        + project
        + " left the task"
        + (closed ? ", its request closed" : "");
  }

  private void close(String taskId, String project, @Nullable String remoteUrl, String requestUrl) {
    Answer<String> closed = codeHost.closeRequest(project, remoteUrl, requestUrl);
    if (closed.facts().isEmpty()) {
      throw new PortFailure(
          "the host did not close the request of " + project + ": " + closed.failure());
    }
    log.atInfo()
        .setMessage("request closed")
        .addKeyValue("task", taskId)
        .addKeyValue("project", project)
        .addKeyValue("request", requestUrl)
        .log();
  }
}
