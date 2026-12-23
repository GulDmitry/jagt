package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.brief.SessionCases;
import dev.jagt.orchestrator.service.report.reply.AllowedReplies;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import lombok.With;

@With
public record TestAllowedRepliesBuilder(Path root) {

  public static TestAllowedRepliesBuilder allowedReplies() {
    return new TestAllowedRepliesBuilder(Path.of("/state"));
  }

  public AllowedReplies build(StateService state) {
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults().withRoot(root.toString()).withData(root.toString()),
            FakeHost.machine());
    return new AllowedReplies(new SessionCases(paths), state);
  }
}
