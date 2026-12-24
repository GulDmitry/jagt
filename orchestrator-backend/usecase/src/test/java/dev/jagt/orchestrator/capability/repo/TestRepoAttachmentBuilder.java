package dev.jagt.orchestrator.capability.repo;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.RepoAttach;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;

public record TestRepoAttachmentBuilder() {

  public static TestRepoAttachmentBuilder repoAttachment() {
    return new TestRepoAttachmentBuilder();
  }

  RepoAttachment build(
      ConfigService config, StateService state, RepoAttach worktrees, StepRelay relay) {
    return new RepoAttachment(config, state, worktrees, relay);
  }
}
