package dev.jagt.orchestrator.job.conflict;

import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.deploy.ConflictEnding;
import dev.jagt.orchestrator.job.deploy.DeployPipelines;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Records a red-pipeline conflict disproved by a later green pipeline on its deploy branch. */
@Component
@RequiredArgsConstructor
class LaterGreenRead implements ConflictRead {

  private final ConfigService configService;
  private final DeployPipelines pipelines;
  private final FlowReports reports;

  @Override
  public ConflictEnding ending() {
    return ConflictEnding.LATER_GREEN;
  }

  @Override
  public boolean read(String taskId, TaskState task) {
    if (!pipelines.redConflictDisproved(task)) {
      return false;
    }
    String branches = DeployTargets.deployBranches(task, configService.load().projects());
    reports.deployRedDisproved(
        taskId, Generation.of(Generation.Kind.DEPLOY_COMMIT, task), "deployed to " + branches);
    return true;
  }
}
