package dev.jagt.orchestrator.capability.repo;

import static dev.jagt.orchestrator.capability.repo.TestRepoAttachmentBuilder.repoAttachment;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.RepoAttach;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;

public record TestRepoCapabilityBuilder() {

  public static TestRepoCapabilityBuilder repoCapability() {
    return new TestRepoCapabilityBuilder();
  }

  public RepoCapability build(
      ConfigService config, StateService state, RepoAttach worktrees, StepRelay relay) {
    return new RepoCapability(repoAttachment().build(config, state, worktrees, relay));
  }
}
