package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.master.TestPanelBriefsBuilder.panelBriefs;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MasterPromptsDecisionRulesTest {

  private final PanelBriefs briefsPair = panelBriefs().build();
  private final TaskState reviewPending =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.REVIEW_PENDING).build();
  private final TaskState inProgress =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS).build();

  @Test
  void asksTheMasterToPickTheRouteNeedingNoExtraRightsWhereTheTicketNamesTwo() {
    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            inProgress,
            briefsPair,
            new PanelAsked(
                "route A or route B?", "", List.of(), List.of(), false, Optional.empty()),
            new TicketReach(false, ""));

    assertThat(prompt).contains("which of the ticket's own routes", "no right the session lacks");
  }

  @Test
  void asksTheMasterToDecideTheSessionsQuestionRatherThanDeferIt() {

    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            inProgress,
            briefsPair,
            new PanelAsked(
                "outcome=question — keep v2?", "", List.of(), List.of(), false, Optional.empty()),
            new TicketReach(false, ""));

    assertThat(prompt).contains("outcome=question — keep v2?").contains("Never answer question");
  }

  @Test
  void asksTheMasterForTheChangeThatTurnsRedCheckGreenRatherThanAnOverride() {

    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            reviewPending,
            briefsPair,
            new PanelAsked(
                "outcome=question — refactor, or override the gate?",
                "",
                List.of(),
                List.of(),
                false,
                Optional.empty()),
            new TicketReach(false, ""));

    assertThat(prompt)
        .contains(
            "an override, an exception or a human's action is no answer while a change in"
                + " the worktrees can pass it");
  }

  @Test
  void asksTheMasterToTakeTheBestOptionOnceItsAnswersChangedNothing() {

    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            reviewPending,
            briefsPair,
            new PanelAsked(
                "outcome=question — override the gate?",
                "",
                List.of(),
                List.of(),
                true,
                Optional.empty()),
            new TicketReach(false, ""));

    assertThat(prompt).contains("where options remain, recommend the best and take it");
  }

  @Test
  void opensEveryMasterReadOnTheTaskFinishedGreenRatherThanOnJudging() {

    String answer =
        MasterPrompts.answerPrompt(
            "ABC-1",
            reviewPending,
            briefsPair,
            new PanelAsked(
                "outcome=question — keep v2?", "", List.of(), List.of(), false, Optional.empty()),
            new TicketReach(false, ""));
    String review =
        MasterPrompts.shared("judge hard", "never commit unasked", true, new TicketReach(true, ""));

    assertThat(answer)
        .startsWith(
            "<goal>\nYour goal is the task finished: ready to merge, its request's checks green");
    assertThat(review)
        .startsWith(
            "<goal>\nYour goal is the task finished: ready to merge, its request's checks green");
  }
}
