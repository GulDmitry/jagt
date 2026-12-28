package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.master.TestQuotedRoundBuilder.quotedRound;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MasterPromptsRolesAndRulesTest {

  private final QuotedRound emptyRead = quotedRound().build();
  private final TaskState reviewPending =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.REVIEW_PENDING).build();
  private final TaskState planPending =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.PLAN_PENDING).build();
  private static final List<PanelRole> TWO =
      List.of(
          new PanelRole("chaplain", "should it exist", "", List.of(), ""),
          new PanelRole("developer", "is the code right", "", List.of(), ""));

  @Test
  void definesAllFiveSeveritiesToThePlanReaderAsToEveryRoundReader() {

    String prompt =
        MasterPrompts.planPrompt(
            "ABC-1",
            planPending,
            "judge hard",
            "1. add the v3 route",
            emptyRead,
            false,
            new TicketReach(true, ""));

    assertThat(prompt)
        .contains(
            "- blocking: someone relying on it today breaks.",
            "- wrong: not what the ticket asks.",
            "- unguarded: right, but nothing fails when it breaks.",
            "- unproven: you would decide it",
            "- noise: style or taste.")
        .doesNotContain("Only noise lets the plan pass");
  }

  @Test
  void rulesWordingGlossaryAndStyleNeverStopTheRound() {

    String prompt =
        MasterPrompts.planPrompt(
            "ABC-1",
            planPending,
            "judge hard",
            "1. add the v3 route",
            emptyRead,
            false,
            new TicketReach(true, ""));

    assertThat(prompt)
        .contains(
            "only for correctness or a stated requirement",
            "wording, glossary and style are noise");
  }

  @Test
  void tagsTheRoleAndForbidsPreambleInEveryMasterPrompt() {
    QuotedRound read = emptyRead;

    assertThat(MasterPrompts.prompt(TWO.getFirst()))
        .startsWith("<role>You are the chaplain")
        .endsWith("</role>\nRespond directly, no preamble.");
    assertThat(
            MasterPrompts.planPrompt(
                "ABC-1", planPending, "judge hard", "", read, false, new TicketReach(true, "")))
        .contains("<role>You judge the plan of task ABC-1")
        .endsWith("Respond directly, no preamble.");
    assertThat(
            MasterPrompts.answerPrompt(
                "ABC-1",
                planPending,
                new PanelBriefs("judge hard", "author"),
                new PanelAsked("keep v2?", "", List.of(), List.of(), false, Optional.empty()),
                new TicketReach(true, "")))
        .contains("<role>You stand in for the human on task ABC-1.</role>")
        .endsWith("Respond directly, no preamble.");
  }

  @Test
  void holdsEveryReviewerToWhatEarlierRoundsSettled() {

    String prompt =
        MasterPrompts.quote(
            "ABC-1",
            reviewPending,
            new QuotedRound("", "", "", "- keep the extraction per the human", List.of(), ""));

    assertThat(prompt).contains("binding").contains("- keep the extraction per the human");
  }
}
