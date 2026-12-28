package dev.jagt.orchestrator.service.round;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import java.nio.file.Path;
import lombok.With;

@With
public record TestSessionBriefsBuilder(Path root) {

  public static TestSessionBriefsBuilder sessionBriefs() {
    return new TestSessionBriefsBuilder(Path.of("/state"));
  }

  public SessionBrief build() {
    return new SessionBrief(orchestratorPaths().withRoot(root).build());
  }
}
