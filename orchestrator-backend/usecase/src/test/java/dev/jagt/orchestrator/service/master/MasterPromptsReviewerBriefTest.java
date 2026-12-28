package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.master.TestQuotedRoundBuilder.quotedRound;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import org.junit.jupiter.api.Test;

class MasterPromptsReviewerBriefTest {

  private final QuotedRound emptyRead = quotedRound().build();

  @Test
  void showsEachReviewerTheBriefTheAuthorWorkedTo() {
    String shared =
        MasterPrompts.shared(
            "judge hard", "never commit unasked", false, new TicketReach(true, ""));

    assertThat(shared).contains("never commit unasked");
  }

  @Test
  void tellsEachReviewerTheFlagsItsGitReadsMustCarry() {
    String shared =
        MasterPrompts.shared(
            "judge hard", "never commit unasked", false, new TicketReach(true, ""));

    assertThat(shared).contains("`--no-ext-diff --no-textconv`");
  }

  @Test
  void tellsEachReviewerHowToReadWorktreePastTheFirst() {
    String shared =
        MasterPrompts.shared(
            "judge hard", "never commit unasked", false, new TicketReach(true, ""));

    assertThat(shared).contains("`git -C <worktree>`");
  }

  @Test
  void tellsEachReviewerToReadEveryListedWorktreeByAbsolutePathWithoutShellDetours() {
    TaskState twoRepos =
        TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(TaskRepo.of("proj", "/wt/ABC-1-proj"), TaskRepo.of("lib", "/wt/ABC-1-lib")))
            .build();

    String prompt = MasterPrompts.quote("ABC-1", twoRepos, emptyRead);
    String shared =
        MasterPrompts.shared(
            "judge hard", "never commit unasked", false, new TicketReach(true, ""));

    assertThat(prompt).contains("/wt/ABC-1-proj", "/wt/ABC-1-lib");
    assertThat(shared)
        .contains("no `cd`)")
        .contains("Read, Grep and Glob take absolute paths into each worktree listed");
  }

  @Test
  void letsReviewerStandingInForTheHumanDecideWhatItWouldHaveAsked() {
    String shared =
        MasterPrompts.shared("judge hard", "never commit unasked", true, new TicketReach(true, ""));

    assertThat(shared).contains("never answer question");
  }
}
