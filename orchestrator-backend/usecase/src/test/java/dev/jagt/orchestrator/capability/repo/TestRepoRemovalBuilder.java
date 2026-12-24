package dev.jagt.orchestrator.capability.repo;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.repo.RepoDeparture;

public record TestRepoRemovalBuilder() {

  public static TestRepoRemovalBuilder repoRemoval() {
    return new TestRepoRemovalBuilder();
  }

  RepoRemoval build(StateService state, CodeHost codeHost, RepoDeparture departure) {
    return new RepoRemoval(state, codeHost, departure);
  }
}
