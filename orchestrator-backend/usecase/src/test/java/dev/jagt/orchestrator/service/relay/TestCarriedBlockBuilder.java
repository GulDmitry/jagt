package dev.jagt.orchestrator.service.relay;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.testing.TestSessionRolesBuilder;
import lombok.With;

@With
public record TestCarriedBlockBuilder() {

  public static TestCarriedBlockBuilder carriedBlock() {
    return new TestCarriedBlockBuilder();
  }

  public CarriedBlock build(WorktreeDiffs changes, AgentTranscript runtime) {
    return new CarriedBlock(
        changes, TestSessionRolesBuilder.sessionRoles().withTranscript(runtime).build());
  }
}
