package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.master.TestPanelBriefsBuilder.panelBriefs;
import static dev.jagt.orchestrator.service.master.TestQuotedRoundBuilder.quotedRound;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MasterPromptsRefusedReadsTest {

  private final QuotedRound emptyRead = quotedRound().build();
  private final PanelBriefs briefsPair = panelBriefs().build();
  private final TaskState planPending =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.PLAN_PENDING).build();
  private final TaskState inProgress =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS).build();

  @Test
  void countsNoFencedOrReplacedReadAsFailureWhenReviewing() {
    String shared =
        MasterPrompts.shared(
            "judge hard", "never commit unasked", false, new TicketReach(true, ""));

    assertThat(shared)
        .contains(
            "review_replies.md is fenced",
            "or one another read replaced, is never a failure: decide on the code and the"
                + " question");
  }

  @Test
  void countsNoFencedOrReplacedReadAsFailureWhenJudgingPlan() {
    String prompt =
        MasterPrompts.planPrompt(
            "ABC-1",
            planPending,
            "judge hard",
            "1. tag v1",
            emptyRead,
            false,
            new TicketReach(true, ""));

    assertThat(prompt)
        .contains(
            "review_replies.md is fenced",
            "or one another read replaced, is never a failure: decide on the code and the"
                + " question");
  }

  @Test
  void decidesFromTheCodeAndTheQuestionWhenReviewRepliesIsFencedAnsweringQuestion() {
    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            inProgress,
            briefsPair,
            new PanelAsked("keep v2?", "", List.of(), List.of(), false, Optional.empty()),
            new TicketReach(true, ""));

    assertThat(prompt)
        .contains(
            "review_replies.md is fenced", "never a failure: decide on the code and the question")
        .doesNotContain("blank unless something stopped you reading");
  }
}
