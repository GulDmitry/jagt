package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.HostPipelines;
import dev.jagt.orchestrator.testing.FakeHostPipelines;
import java.util.List;

class ChosenPipelinesFakeContractTest extends ChosenPipelinesContractTest {

  private final HostPipelines host =
      new FakeHostPipelines()
          .withRunOn(RED_SHA, new CommitPipeline("failed", RUN_URL), List.of(BUILD_FAILED));

  @Override
  HostPipelines host() {
    return host;
  }
}
