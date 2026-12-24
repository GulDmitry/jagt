package dev.jagt.orchestrator.capability.repo;

import static dev.jagt.orchestrator.capability.repo.TestRepoRemovalBuilder.repoRemoval;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.repo.RepoDeparture;

public record TestRemoveRepoCapabilityBuilder() {

  public static TestRemoveRepoCapabilityBuilder removeRepoCapability() {
    return new TestRemoveRepoCapabilityBuilder();
  }

  public RemoveRepoCapability build(
      StateService state, CodeHost codeHost, RepoDeparture departure) {
    return new RemoveRepoCapability(repoRemoval().build(state, codeHost, departure));
  }
}
