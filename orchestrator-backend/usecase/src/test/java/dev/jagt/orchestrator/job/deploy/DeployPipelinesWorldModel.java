package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.job.TestDeployedTaskBuilder.deployedTask;
import static dev.jagt.orchestrator.job.deploy.TestDeployPipelinesBuilder.deployPipelines;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.mockito.Mockito;

record DeployPipelinesWorldModel(
    CodeHost pipelines, RedCauses causes, DeployPipelines deploys, TaskState deployed) {

  static DeployPipelinesWorldModel of(Instant now) {
    CodeHost pipelines = Mockito.mock(CodeHost.class);
    RedCauses causes = Mockito.mock(RedCauses.class);
    return new DeployPipelinesWorldModel(
        pipelines,
        causes,
        deployPipelines()
            .build(
                pipelines,
                causes,
                Mockito.mock(DeployFixWorktrees.class),
                stateService().build(),
                Clock.fixed(now, ZoneOffset.UTC)),
        deployedTask().build());
  }
}
