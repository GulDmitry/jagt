package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.git.BranchQueries;
import dev.jagt.orchestrator.testing.FakeGitProcesses;

record TestBranchQueriesBuilder(FakeGitProcesses git) {

  BranchQueries build() {
    return new BranchQueries(git.commands());
  }
}
