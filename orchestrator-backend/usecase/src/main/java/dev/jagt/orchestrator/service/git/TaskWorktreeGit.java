package dev.jagt.orchestrator.service.git;

import org.springframework.stereotype.Component;

/** The git collaborators a task's worktrees are cut, read and removed with. */
@Component
public record TaskWorktreeGit(
    BranchQueries queries,
    RepositoryReads reads,
    WorktreeCreation creation,
    WorktreeDisposal disposal,
    CheckoutFreeing freeing) {}
