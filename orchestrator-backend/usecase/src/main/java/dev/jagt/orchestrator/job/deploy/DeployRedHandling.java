package dev.jagt.orchestrator.job.deploy;

import dev.jagt.orchestrator.flow.DeployReports;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.job.deploy.DeployPipelines.Kind;
import dev.jagt.orchestrator.job.deploy.DeployPipelines.Reading;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.DeployRedLine;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** What a red deploy pipeline becomes: waiting, green on a later pipeline, or handed back. */
@Slf4j
@RequiredArgsConstructor
class DeployRedHandling {

  private final CodeHost codeHost;
  private final RedCauses causes;
  private final DeployFixWorktrees fixes;
  private final DeployReports reports;

  boolean greenSince(TaskState task, Deployment.Target held) {
    Optional<TaskRepo> repo = task.placement().repo(held.project());
    if (repo.isEmpty()) {
      return true;
    }
    String remoteUrl = repo.get().remoteUrl();
    if (!held.landed() || remoteUrl == null || remoteUrl.isBlank()) {
      return false;
    }
    return codeHost
        .onBranchSince(
            held.project(), remoteUrl, held.deployBranch(), Objects.requireNonNull(held.tip()))
        .facts()
        .filter(read -> read.hosted() && Pipeline.of(read.status()) == Pipeline.GREEN)
        .isPresent();
  }

  Reading red(
      String taskId,
      TaskState task,
      Deployment.Target landed,
      String label,
      String at,
      String url) {
    String project = landed.project();
    RedCauses.Verdict verdict = causes.judgeDeploy(taskId, project, url);
    if (verdict.cause() == RedCause.INFRASTRUCTURE) {
      return Reading.waiting(at + "red on infrastructure, " + verdict.waiting());
    }
    if (verdict.stop().isPresent()) {
      return Reading.waiting(at + "red on infrastructure, " + verdict.stop().get().reading());
    }
    if (greenSince(task, landed)) {
      return Reading.green();
    }
    if (!landed.retriedTip()
        && retried(taskId, project, url, Objects.requireNonNull(landed.tip()))) {
      return Reading.waiting(at + "red, re-run once before it is handed back");
    }
    Optional<String> unopened = fixes.open(task, taskId, project);
    if (unopened.isPresent()) {
      return Reading.waiting(
          at + "red on the code, its deploy worktree not opened: " + unopened.get());
    }
    String failed = verdict.failed().isEmpty() ? "" : ", failed " + verdict.failed();
    return new Reading(
        Kind.RED, DeployRedLine.CAUSE + ": " + label + failed, project, url, List.of());
  }

  /**
   * A red the code may own is re-run once per push: a failing job of another change, or a flaky
   * one, passes the second time.
   */
  private boolean retried(String taskId, String project, String url, String tip) {
    reports.deployRetried(taskId, project, tip);
    Answer<String> sent = codeHost.retryFailed(project, url);
    if (sent.facts().isPresent()) {
      log.atInfo()
          .setMessage("deploy pipeline retried")
          .addKeyValue("task", taskId)
          .addKeyValue("project", project)
          .addKeyValue("url", url)
          .log();
      return true;
    }
    log.atWarn()
        .setMessage("deploy pipeline not retried")
        .addKeyValue("task", taskId)
        .addKeyValue("project", project)
        .addKeyValue("cause", sent.failure())
        .addKeyValue("effect", "the red is handed back as it stands")
        .log();
    return false;
  }
}
