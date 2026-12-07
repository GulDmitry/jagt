package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import dev.jagt.orchestrator.service.git.WorktreeCreation;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.testing.FakeGitProcesses;

record TestTaskWorktreeGitBuilder(
    FakeGitProcesses git,
    RepositoryReads reads,
    WorktreeCreation creation,
    WorktreeDisposal disposal) {

  TaskWorktreeGit build() {
    return new TaskWorktreeGit(
        new TestBranchQueriesBuilder(git).build(),
        reads,
        creation,
        disposal,
        new TestCheckoutFreeingBuilder(git).build());
  }
}
