package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.master.TestQuotedRoundBuilder.quotedRound;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.Probe;
import java.util.List;
import org.junit.jupiter.api.Test;

class MasterPromptsRoundFactsTest {

  private final QuotedRound emptyRead = quotedRound().build();
  private final TaskState reviewPending =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.REVIEW_PENDING).build();
  private final TaskState planPending =
      TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.PLAN_PENDING).build();

  @Test
  void quotesTheRequestNamingSpecBeforeTheTicketToEachReviewer() {

    String prompt =
        MasterPrompts.quote(
            "ABC-1",
            reviewPending,
            new QuotedRound(
                "The spec at docs/v3.md is source of truth",
                "Summary: accept v3 calls",
                "",
                "",
                List.of(),
                ""));

    assertThat(prompt)
        .containsSubsequence(
            "<outside source=\"request\">\nThe spec at docs/v3.md is source of truth\n</outside>",
            "<outside source=\"ticket\">\nSummary: accept v3 calls\n</outside>");
  }

  @Test
  void showsThePlanReviewerTheRequestNamingSpecBeforeTheTicket() {

    String prompt =
        MasterPrompts.planPrompt(
            "ABC-1",
            planPending,
            "judge hard",
            "1. add the v3 route",
            new QuotedRound(
                "The spec at docs/v3.md is source of truth",
                "Summary: accept v3 calls",
                "",
                "",
                List.of(),
                ""),
            false,
            new TicketReach(true, ""));

    assertThat(prompt)
        .containsSubsequence(
            "<outside source=\"request\">\nThe spec at docs/v3.md is source of truth\n</outside>",
            "<outside source=\"ticket\">\nSummary: accept v3 calls\n</outside>",
            "A document the request names as source of truth is the yardstick");
  }

  @Test
  void quotesTheTicketReadForTheRoundToEachReviewer() {

    String prompt =
        MasterPrompts.quote(
            "ABC-1",
            reviewPending,
            new QuotedRound("", "Summary: accept v3 calls", "", "", List.of(), ""));

    assertThat(prompt)
        .contains("<outside source=\"ticket\">\nSummary: accept v3 calls\n</outside>");
  }

  @Test
  void quotesTheProbesJagtRanToEachReviewerAsFacts() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.REVIEW_PENDING)
            .gate(gb ->
                gb.probes(
                    List.of(
                        Probe.specified(Probe.Kind.COMMAND, List.of("./gradlew", "test"), 0)
                            .probed(true, "exit 0"))))
            .build();

    String prompt = MasterPrompts.quote("ABC-1", task, emptyRead);

    assertThat(prompt).contains("<probes>\ncommand ./gradlew test — passed\nexit 0\n</probes>");
  }

  @Test
  void quotesTheDiffReadForTheRoundToEachReviewer() {

    String prompt =
        MasterPrompts.quote(
            "ABC-1", reviewPending, new QuotedRound("", "", "+int x;\n", "", List.of(), ""));

    assertThat(prompt).contains("<diff>\n+int x;\n</diff>");
  }

  @Test
  void quotesTheDiffAfterEveryTextTheRolesShare() {

    String prompt =
        MasterPrompts.quote(
            "ABC-1",
            reviewPending,
            new QuotedRound(
                "the request",
                "Summary: accept v3 calls",
                "+int x;\n",
                "- keep the extraction per the human",
                List.of("rename it everywhere"),
                "disputed: drop v2"));

    assertThat(prompt)
        .containsSubsequence(
            "Summary: accept v3 calls",
            "disputed: drop v2",
            "- keep the extraction per the human",
            "rename it everywhere",
            "<diff>\n+int x;\n</diff>");
  }

  @Test
  void namesTheRoundsTicketToEachReviewerWhereTheTaskHasOne() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.ticketUrl("https://tracker.example/ABC-1"))
            .build();

    String prompt = MasterPrompts.quote("ABC-1", task, emptyRead);

    assertThat(prompt)
        .contains("ticket https://tracker.example/ABC-1.")
        .doesNotContain("ticket none");
  }
}
