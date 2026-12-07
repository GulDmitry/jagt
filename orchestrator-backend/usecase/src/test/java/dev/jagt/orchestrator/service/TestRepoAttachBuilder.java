package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import java.nio.file.Path;

record TestRepoAttachBuilder(
    Path root,
    ConfigService config,
    StateService state,
    TaskWorktreeGit worktreeGit,
    WorktreeSetup setup) {

  RepoAttach build() {
    return new RepoAttach(
        state,
        worktreeGit,
        setup,
        new TestBranchLookupBuilder(config, state, worktreeGit).build(),
        new TestNewTaskWorktreesBuilder(root, config, state, worktreeGit, setup).worktrees());
  }
}
