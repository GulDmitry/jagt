package dev.jagt.orchestrator.job.review;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.service.git.BoundedGit;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.git.ChangedFiles;
import dev.jagt.orchestrator.service.git.CommitReads;
import dev.jagt.orchestrator.service.git.DiffReads;
import dev.jagt.orchestrator.service.git.GitCommands;
import dev.jagt.orchestrator.service.git.StackedBase;
import dev.jagt.orchestrator.service.git.TransportReach;
import dev.jagt.orchestrator.service.git.TreeChanges;
import dev.jagt.orchestrator.service.git.WorktreeRemoval;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.worktree.change.RoundDiffs;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.service.worktree.change.WorktreeRepos;
import dev.jagt.orchestrator.testing.FakeProcesses;
import java.util.Optional;

record JobGitModel(
    GitCommands git, WorktreeRemoval removal, WorktreeChanges changes, WorktreeDiffs diffs) {

  static JobGitModel of(JobStageModel stage, JobConfigModel base) {
    FakeProcesses processes = new FakeProcesses(stage.root().resolve(".fake"));
    GitCommands git =
        new GitCommands(
            processes, _ -> Optional.empty(), new TransportReach(new ReachLedger(), processes));
    WorktreeRemoval removal = new WorktreeRemoval(git, _ -> {}, mock(WorktreeContainers.class));
    DiffReads diffReads = new DiffReads(git, base.runtime(), new BoundedGit(processes));
    WorktreeChanges changes =
        new WorktreeChanges(
            new WorktreeRepos(base.config()),
            new TreeChanges(git, base.runtime()),
            new BranchPosition(git),
            new StackedBase(git));
    WorktreeDiffs diffs =
        new WorktreeDiffs(
            new WorktreeRepos(base.config()),
            diffReads,
            new ChangedFiles(git, base.runtime(), diffReads),
            new RoundDiffs(
                new WorktreeRepos(base.config()), diffReads, new CommitReads(git, diffReads)));
    return new JobGitModel(git, removal, changes, diffs);
  }
}
