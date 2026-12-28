package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.master.TestPanelBriefsBuilder.panelBriefs;
import static dev.jagt.orchestrator.service.master.TestQuotedRoundBuilder.quotedRound;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class MasterPromptsSessionFactsTest {

  private final QuotedRound emptyRead = quotedRound().build();
  private final PanelBriefs briefsPair = panelBriefs().build();
  private final TaskState reviewPending =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.REVIEW_PENDING).build();
  private final TaskState planPending =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.PLAN_PENDING).build();
  private final TaskState inProgress =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS).build();

  @Test
  void quotesWhatTheHumanTypedToTheSessionToEachReviewer() {

    String prompt =
        MasterPrompts.quote(
            "ABC-1",
            reviewPending,
            new QuotedRound(
                "", "", "", "- keep the old field name", List.of("rename it everywhere"), ""));

    assertThat(prompt).contains("<human_said>\nrename it everywhere\n</human_said>");
  }

  @Test
  void quotesTheSessionsNotesSoReviewerCanCheckWhatItDisputed() {

    String prompt =
        MasterPrompts.quote(
            "ABC-1",
            reviewPending,
            new QuotedRound(
                "", "", "", "", List.of(), "disputed: drop v2 — Api.kt:12 has no caller"));

    assertThat(prompt)
        .contains("<session_notes>\ndisputed: drop v2 — Api.kt:12 has no caller\n</session_notes>");
  }

  @Test
  void quotesWhatTheHumanTypedToTheSessionWhenAnsweringInTheirStead() {

    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            inProgress,
            briefsPair,
            new PanelAsked(
                "outcome=question — rename the field?",
                "",
                List.of("rename it everywhere"),
                List.of(),
                false,
                Optional.empty()),
            new TicketReach(false, ""));

    assertThat(prompt).contains("<human_said>\nrename it everywhere\n</human_said>");
  }

  @Test
  void quotesTheSessionsNotesToThePlanReader() {

    String prompt =
        MasterPrompts.planPrompt(
            "ABC-1",
            planPending,
            "judge hard",
            "1. add the v3 route",
            new QuotedRound("", "", "", "", List.of(), "disputed: the ticket row 2"),
            false,
            new TicketReach(true, ""));

    assertThat(prompt).contains("<session_notes>\ndisputed: the ticket row 2\n</session_notes>");
  }

  @Test
  void quotesTheFirstTwentyWorktreesWithTheTotalOfTheRest() {
    TaskState epic =
        TaskStateBuilder.of("proj", "/wt/r0", TaskStatus.REVIEW_PENDING)
            .repos(IntStream.range(0, 22).mapToObj(i -> TaskRepo.of("r" + i, "/wt/r" + i)).toList())
            .build();

    String prompt = MasterPrompts.quote("ABC-1", epic, emptyRead);

    assertThat(prompt).contains("/wt/r19, ", "… 2 more of 22").doesNotContain("/wt/r20");
  }

  @Test
  void quotesTheLastWorktreeOfTwentyWithoutFoldedCount() {
    TaskState epic =
        TaskStateBuilder.of("proj", "/wt/r0", TaskStatus.REVIEW_PENDING)
            .repos(IntStream.range(0, 20).mapToObj(i -> TaskRepo.of("r" + i, "/wt/r" + i)).toList())
            .build();

    String prompt = MasterPrompts.quote("ABC-1", epic, emptyRead);

    assertThat(prompt).contains("/wt/r19]").doesNotContain("more of");
  }
}
