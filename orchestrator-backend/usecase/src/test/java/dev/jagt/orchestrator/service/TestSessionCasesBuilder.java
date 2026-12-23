package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;

import dev.jagt.orchestrator.config.role.brief.SessionCases;
import java.nio.file.Path;
import lombok.With;

@With
public record TestSessionCasesBuilder(Path root) {

  public static TestSessionCasesBuilder sessionCases() {
    return new TestSessionCasesBuilder(Path.of("/state"));
  }

  public SessionCases build() {
    return new SessionCases(orchestratorPaths().withRoot(root).build());
  }
}
