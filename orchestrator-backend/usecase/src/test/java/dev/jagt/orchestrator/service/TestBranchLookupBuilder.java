package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.git.TaskWorktreeGit;

record TestBranchLookupBuilder(
    ConfigService config, StateService state, TaskWorktreeGit worktreeGit) {

  TaskBranchLookup build() {
    return new TaskBranchLookup(config, state, worktreeGit);
  }
}
