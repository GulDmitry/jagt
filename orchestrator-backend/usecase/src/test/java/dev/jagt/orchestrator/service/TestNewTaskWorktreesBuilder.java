package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;

import dev.jagt.orchestrator.service.git.TaskWorktreeGit;
import java.nio.file.Path;

record TestNewTaskWorktreesBuilder(
    Path root,
    ConfigService config,
    StateService state,
    TaskWorktreeGit worktreeGit,
    WorktreeSetup setup) {

  NewTaskWorktrees worktrees() {
    TaskBranchLookup branches = new TestBranchLookupBuilder(config, state, worktreeGit).build();
    return new NewTaskWorktrees(
        worktreeGit,
        setup,
        orchestratorPaths().withRoot(root.resolve("data")).build(),
        branches,
        new TestTaskOpeningBuilder(state, branches).build());
  }
}
