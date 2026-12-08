package dev.jagt.orchestrator.job.deploy;

import dev.jagt.orchestrator.flow.DeployReports;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.service.StateService;
import java.time.Clock;

public record TestDeployPipelinesBuilder() {

  public static TestDeployPipelinesBuilder deployPipelines() {
    return new TestDeployPipelinesBuilder();
  }

  public DeployPipelines build(
      CodeHost pipelines,
      RedCauses causes,
      DeployFixWorktrees fixes,
      StateService state,
      Clock clock) {
    return new DeployPipelines(pipelines, causes, fixes, clock, new DeployReports(state, clock));
  }
}
