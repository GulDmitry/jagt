package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionCasesBuilder.sessionCases;

import dev.jagt.orchestrator.service.report.reply.AllowedReplies;
import java.nio.file.Path;
import lombok.With;

@With
public record TestAllowedRepliesBuilder(Path root) {

  public static TestAllowedRepliesBuilder allowedReplies() {
    return new TestAllowedRepliesBuilder(Path.of("/state"));
  }

  public AllowedReplies build(StateService state) {
    return new AllowedReplies(sessionCases().withRoot(root).build(), state);
  }
}
