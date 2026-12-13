package dev.jagt.orchestrator.service.launch;

import static dev.jagt.orchestrator.job.TestSessionBriefBuilder.sessionBrief;
import static dev.jagt.orchestrator.service.TestNewRepoBuilder.proj;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.conflict.SessionBriefWorldModel;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ResumeInstructionsSessionBriefTest {

  @TempDir private Path root;
  private SessionBriefWorldModel world;

  @BeforeEach
  void openState() {
    world = new SessionBriefWorldModel(root);
  }

  @Test
  void resumeAsksForTheOneRewriteTheBriefExceptsOnItsOwnBranch() throws Exception {
    NewRepo repo =
        proj()
            .withProject("web")
            .withProjectPath(Path.of("/repo/web"))
            .withWorktree(Path.of("/w/widget-fix"))
            .withGitDir(Path.of("/repo/web/.git"))
            .withDeployBranch("dev")
            .build();
    final String brief =
        sessionBrief()
            .withRoot(root)
            .withTask("widget-fix")
            .build(world.scenarios(), repo, List.of(repo));
    String instructions =
        ResumeInstructions.of("widget-fix", "https://host/mr/7", "origin/main", Remote.ORIGIN);

    assertThat(instructions)
        .contains("`git rebase --continue`", "`git push --force-with-lease origin widget-fix`")
        .doesNotContain("cherry-pick", "--amend");
    assertThat(brief).contains("`push --force-with-lease`", "push only to `widget-fix`");
  }
}
