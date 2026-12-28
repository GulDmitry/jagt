package dev.jagt.orchestrator.job.deploy;

import dev.jagt.orchestrator.flow.DeployReports;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.job.deploy.DeployPipelines.Kind;
import dev.jagt.orchestrator.job.deploy.DeployPipelines.Reading;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.DeployRedLine;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/** What a red deploy pipeline no later green holds becomes: waiting, or handed back. */
@RequiredArgsConstructor
class DeployRedHandling {

  private final RedCauses causes;
  private final DeployFixWorktrees fixes;
  private final DeployReports reports;

  Reading red(
      String taskId,
      TaskState task,
      Deployment.Target landed,
      String label,
      String at,
      String url) {
    String project = landed.project();
    RedCauses.Verdict verdict = causes.judgeDeploy(new TaskProject(taskId, project), url);
    if (verdict.cause() == RedCause.INFRASTRUCTURE) {
      return Reading.waiting(at + "red on infrastructure, " + verdict.waiting());
    }
    if (!landed.retriedTip()) {
      if (landed.redUrl() == null) {
        reports.deployRedRead(taskId, project, url);
      }
      return Reading.waiting(at + "red, re-run once before it is handed back");
    }
    Optional<String> unopened = fixes.open(task, taskId, project);
    if (unopened.isPresent()) {
      return new Reading(
          Kind.UNOPENED,
          at + "red on the code, its deploy worktree not opened: " + unopened.get(),
          project,
          url,
          List.of());
    }
    String failed = verdict.failed().isEmpty() ? "" : ", failed " + verdict.failed();
    return new Reading(
        Kind.RED, DeployRedLine.CAUSE + ": " + label + failed, project, url, List.of());
  }
}
