package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.master.TestPanelBriefsBuilder.panelBriefs;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MasterPromptsQuestionReadsTest {

  private final PanelBriefs briefsPair = panelBriefs().build();
  private final TaskState inProgress =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS).build();

  @Test
  void tellsTheMasterAnsweringQuestionHowToWriteItsGitReads() {

    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            inProgress,
            briefsPair,
            new PanelAsked(
                "outcome=question — keep v2?", "", List.of(), List.of(), false, Optional.empty()),
            new TicketReach(true, ""));

    assertThat(prompt).contains("`--no-ext-diff --no-textconv`", "`git -C <worktree>`");
  }

  @Test
  void returnsFactQuestionNamingNoSearchedSourceWithFindIt() {
    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            inProgress,
            briefsPair,
            new PanelAsked(
                "which customer is it?", "", List.of(), List.of(), false, Optional.empty()),
            new TicketReach(true, ""));

    assertThat(prompt).contains("naming no source it searched", "`find it`");
  }

  @Test
  void tellsTheMasterAnsweringQuestionToReadOnlyWorktreesAndNotToStayUndecidedOnRefusedRead() {
    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            inProgress,
            briefsPair,
            new PanelAsked("keep v2?", "", List.of(), List.of(), false, Optional.empty()),
            new TicketReach(true, ""));

    assertThat(prompt)
        .contains(
            "The task's worktrees are the only code you read.",
            "A refused read is never by itself a ground to leave the answer undecided",
            "name what you could not read");
  }

  @Test
  void tellsTheMasterWhichMovesItsCasesAllowWhereItsLastPressWasRefused() {
    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            inProgress,
            briefsPair,
            new PanelAsked(
                "keep v2?",
                "",
                List.of(),
                List.of(),
                false,
                Optional.of(List.of("deploy", "ship"))),
            new TicketReach(true, ""));

    assertThat(prompt).contains("no case allows at this status", "allow here: deploy, ship.");
  }

  @Test
  void tellsTheMasterNoMoveIsAllowedWhereItsCasesAllowNone() {
    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            inProgress,
            briefsPair,
            new PanelAsked("keep v2?", "", List.of(), List.of(), false, Optional.of(List.of())),
            new TicketReach(true, ""));

    assertThat(prompt).contains("allow here: none.");
  }

  @Test
  void tellsTheMasterAnsweringQuestionWithNoServerThatTheTicketWasNeverRead() {

    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            inProgress,
            briefsPair,
            new PanelAsked(
                "outcome=question — keep v2?", "", List.of(), List.of(), false, Optional.empty()),
            new TicketReach(false, ""));

    assertThat(prompt).contains("The ticket was not read").doesNotContain("Read the ticket");
  }

  @Test
  void quotesWhatJagtReadFromTheTrackerAsTheAnswerToTheMaster() {
    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            inProgress,
            briefsPair,
            new PanelAsked(
                "Is ABC-7 closed?",
                "",
                List.of(),
                List.of("ABC-7: status \"Done\", at the stage that closes work: yes"),
                false,
                Optional.empty()),
            new TicketReach(false, ""));

    assertThat(prompt)
        .contains(
            "<tracker_facts>\nABC-7: status \"Done\", at the stage that closes work: yes\n"
                + "</tracker_facts>");
  }

  @Test
  void quotesNoTrackerFactsWhereTheQuestionNamesNoTicket() {
    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            inProgress,
            briefsPair,
            new PanelAsked("keep v2?", "", List.of(), List.of(), false, Optional.empty()),
            new TicketReach(false, ""));

    assertThat(prompt).doesNotContain("tracker_facts");
  }

  @Test
  void namesTheTaskItsWorktreesAndItsTicketToTheMasterAnsweringQuestion() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS)
            .ticket(tb -> tb.ticketUrl("https://tracker.example/ABC-1"))
            .build();

    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            task,
            briefsPair,
            new PanelAsked(
                "outcome=question — keep v2?", "", List.of(), List.of(), false, Optional.empty()),
            new TicketReach(true, ""));

    assertThat(prompt)
        .contains(
            "The task: ABC-1, worktrees [/wt/ABC-1-proj]", "ticket https://tracker.example/ABC-1.");
  }

  @Test
  void namesWhereTheSessionsNotesAndContextLieInEachWorktreeToTheMasterAnsweringQuestion() {
    TaskState task = TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS).build();

    String prompt =
        MasterPrompts.answerPrompt(
            "ABC-1",
            task,
            briefsPair,
            new PanelAsked(
                "outcome=question — keep v2?", "", List.of(), List.of(), false, Optional.empty()),
            new TicketReach(true, ""));

    assertThat(prompt).contains("[/wt/ABC-1-proj/task_notes.md, /wt/ABC-1-proj/task_context.md]");
  }
}
