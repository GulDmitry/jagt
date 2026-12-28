package dev.jagt.orchestrator.job.master;

import dev.jagt.orchestrator.service.worktree.change.KeptPaths;

public record TestHumanPathsBuilder() {

  public static TestHumanPathsBuilder humanPaths() {
    return new TestHumanPathsBuilder();
  }

  HumanPaths build(KeptPaths kept) {
    return new HumanPaths(kept);
  }
}
