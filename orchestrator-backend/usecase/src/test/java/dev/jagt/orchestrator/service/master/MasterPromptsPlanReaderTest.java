package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.master.TestQuotedRoundBuilder.quotedRound;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.Probe;
import java.util.List;
import org.junit.jupiter.api.Test;

class MasterPromptsPlanReaderTest {

  private final QuotedRound emptyRead = quotedRound().build();
  private final TaskState planPending =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.PLAN_PENDING).build();

  @Test
  void showsThePlanReaderTheProbesJagtWillRun() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.PLAN_PENDING)
            .gate(gb ->
                gb.probes(List.of(Probe.specified(Probe.Kind.REF, List.of("refs/tags/v1"), 0))))
            .build();

    String prompt =
        MasterPrompts.planPrompt(
            "ABC-1", task, "judge hard", "1. tag v1", emptyRead, false, new TicketReach(true, ""));

    assertThat(prompt).contains("<probes>\nref refs/tags/v1\n</probes>");
  }

  @Test
  void judgesThePlanAgainstTheTicketItQuotes() {

    String prompt =
        MasterPrompts.planPrompt(
            "ABC-1",
            planPending,
            "judge hard",
            "1. add the v3 route",
            new QuotedRound("", "Summary: accept v3 calls", "", "", List.of(), ""),
            false,
            new TicketReach(true, ""));

    assertThat(prompt)
        .contains(
            "<outside source=\"ticket\">\nSummary: accept v3 calls\n</outside>",
            "<plan>\n1. add the v3 route\n</plan>",
            "whether this plan does what the request and the ticket ask")
        .doesNotContain("<session_notes>", "wrote no plan.md", "never answer question");
  }

  @Test
  void tellsPlanReaderLoadingNoServerThatTheTicketWasNeverRead() {

    String prompt =
        MasterPrompts.planPrompt(
            "ABC-1",
            planPending,
            "judge hard",
            "1. add the v3 route",
            emptyRead,
            false,
            new TicketReach(false, ""));

    assertThat(prompt).doesNotContain("tracker tools").contains("The ticket was not read");
  }

  @Test
  void sendsPlanReaderLoadingServerToItsMcpToolsWhicheverServerThatIs() {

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
        .contains("Read the ticket with your MCP tools")
        .doesNotContain("tracker tools");
  }

  @Test
  void sendsPlanReaderToTheUnreadTicketWhenTheRequestIsQuoted() {

    String prompt =
        MasterPrompts.planPrompt(
            "ABC-1",
            planPending,
            "judge hard",
            "1. add the v3 route",
            new QuotedRound("Add the v3 route", "", "", "", List.of(), ""),
            false,
            new TicketReach(true, ""));

    assertThat(prompt).contains("Read the ticket with your MCP tools");
  }

  @Test
  void tellsPlanReaderHowToWriteItsGitReads() {

    String prompt =
        MasterPrompts.planPrompt(
            "ABC-1",
            planPending,
            "judge hard",
            "1. add the v3 route",
            emptyRead,
            false,
            new TicketReach(true, ""));

    assertThat(prompt).contains("`--no-ext-diff --no-textconv`", "`git -C <worktree>`");
  }

  @Test
  void holdsPlanReaderToTheFactThatTheSessionWroteNoPlan() {

    String prompt =
        MasterPrompts.planPrompt(
            "ABC-1", planPending, "judge hard", "", emptyRead, false, new TicketReach(true, ""));

    assertThat(prompt)
        .contains("The session wrote no plan.md: that alone is not ready.")
        .doesNotContain("<plan>");
  }

  @Test
  void letsPlanReaderStandingInForTheHumanDecideWhatTheTicketLeavesOpen() {

    String prompt =
        MasterPrompts.planPrompt(
            "ABC-1",
            planPending,
            "judge hard",
            "1. add the v3 route",
            emptyRead,
            true,
            new TicketReach(true, ""));

    assertThat(prompt).contains("never answer question");
  }
}
