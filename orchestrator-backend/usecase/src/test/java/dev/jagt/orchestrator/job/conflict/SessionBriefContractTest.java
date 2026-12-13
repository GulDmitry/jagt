package dev.jagt.orchestrator.job.conflict;

import static dev.jagt.orchestrator.job.TestSessionBriefBuilder.sessionBrief;
import static dev.jagt.orchestrator.service.TestNewRepoBuilder.proj;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.job.deploy.DeployConflicts;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.repo.NewRepo;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class SessionBriefContractTest {

  @TempDir private Path root;
  private SessionBriefWorldModel world;

  @BeforeEach
  void openState() {
    world = new SessionBriefWorldModel(root);
  }

  @Test
  void deployConflictIsHandedOnlyInWorktreeTheBriefGrantsAsTheSessionsWithItsMergeExcepted()
      throws Exception {
    NewRepo repo =
        proj()
            .withProject("web")
            .withProjectPath(Path.of("/repo/web"))
            .withWorktree(Path.of("/w/ABC-42"))
            .withGitDir(Path.of("/repo/web/.git"))
            .withDeployBranch("dev")
            .build();
    final String brief =
        sessionBrief().withRoot(root).build(world.scenarios(), repo, List.of(repo));
    world
        .state()
        .putTask(
            "ABC-42", TaskStateBuilder.of("web", "/w/ABC-42", TaskStatus.DEPLOY_CONFLICT).build());

    world
        .handover()
        .hand(
            "ABC-42",
            new DeployConflicts.WaitingConflict(
                root.resolve("tasks/ABC-42/worktrees/web-deploy"),
                false,
                new Conflict.Progress(7, 0, "d"),
                null,
                false,
                new SessionStanding(TaskStatus.DEPLOY_CONFLICT, "NONE", 0, 0)));

    ArgumentCaptor<String> relayed = ArgumentCaptor.captor();
    verify(world.sessionRelay()).writeTaskContext(eq("ABC-42"), relayed.capture());
    assertThat(relayed.getValue())
        .contains(root.resolve("tasks/ABC-42/worktrees/web-deploy").toString(), "`git merge`")
        .doesNotContain("rebase", "cherry-pick", "--force", "--amend", "reset --hard");
    assertThat(brief.lines())
        .anySatisfy(line ->
            assertThat(line)
                .contains(
                    root.resolve("tasks/ABC-42/worktrees/web-deploy").toString(),
                    "yours",
                    "is not a `git merge` of yours"));
  }
}
