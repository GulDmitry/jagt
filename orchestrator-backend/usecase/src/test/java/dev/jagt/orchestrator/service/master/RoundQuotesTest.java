package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoundQuotesTest {

  private final RoundFacts facts = mock(RoundFacts.class);

  @TempDir private Path worktree;

  private RoundQuotes quotes;

  @BeforeEach
  void setUp() {
    quotes = new RoundQuotes(facts, mock(MasterDecisions.class), mock(NamedTickets.class));
  }

  @Test
  void quotesTheRequestTheTicketTheDiffTheDecisionsTheHumanAndTheNotesOfTheRound() {
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    MasterDecisions decisions = mock(MasterDecisions.class);
    when(facts.humanSaid(task)).thenReturn(Optional.of(List.of("keep v2")));
    when(facts.request(task)).thenReturn("Build the v3 calls");
    when(facts.ticket("ABC-1")).thenReturn(Optional.of("Summary: accept v3 calls"));
    when(facts.diff(task)).thenReturn("+int x;\n");
    when(facts.notes(task)).thenReturn("disputed: the guard is right");
    when(decisions.of(task)).thenReturn("- asked: keep v2? — decided: keep it");

    var read = new RoundQuotes(facts, decisions, mock(NamedTickets.class)).round("ABC-1", task);

    assertThat(read)
        .contains(
            new QuotedRound(
                "Build the v3 calls",
                "Summary: accept v3 calls",
                "+int x;\n",
                "- asked: keep v2? — decided: keep it",
                List.of("keep v2"),
                "disputed: the guard is right"));
  }

  @Test
  void quotesPlanRoundWithNoDiff() {
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.PLAN_PENDING).build();
    MasterDecisions decisions = mock(MasterDecisions.class);
    when(facts.humanSaid(task)).thenReturn(Optional.of(List.of("keep v2")));
    when(facts.request(task)).thenReturn("Build the v4 plan");
    when(facts.ticket("ABC-1")).thenReturn(Optional.of("Summary: accept v4 plan"));
    when(facts.notes(task)).thenReturn("disputed: the guard is right");
    when(decisions.of(task)).thenReturn("");

    var read = new RoundQuotes(facts, decisions, mock(NamedTickets.class)).plan("ABC-1", task);

    assertThat(read)
        .contains(
            new QuotedRound(
                "Build the v4 plan",
                "Summary: accept v4 plan",
                "",
                "",
                List.of("keep v2"),
                "disputed: the guard is right"));
  }

  @Test
  void quotesQuestionRoundWithOnlyTheDecisionsAndWhatTheHumanSaid() {
    MasterDecisions decisions = mock(MasterDecisions.class);
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.IN_PROGRESS).build();
    when(facts.humanSaid(task)).thenReturn(Optional.of(List.of("keep v2")));
    when(decisions.of(task)).thenReturn("- settled");

    var read = new RoundQuotes(facts, decisions, mock(NamedTickets.class)).question(task);

    assertThat(read).contains(new QuotedRound("", "", "", "- settled", List.of("keep v2"), ""));
  }

  @Test
  void quotesNoRoundWhereWhatTheHumanTypedCouldNotBeRead() {
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(facts.humanSaid(task)).thenReturn(Optional.empty());

    assertThat(quotes.round("ABC-1", task)).isEmpty();
    assertThat(quotes.plan("ABC-1", task)).isEmpty();
    assertThat(quotes.question(task)).isEmpty();
  }

  @Test
  void passesOnTheChangedPathsTheOwnDiffAndThePlanAsTheFactsReadThem() {
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.PLAN_PENDING).build();
    when(facts.paths(task)).thenReturn(Optional.of(List.of("A.java")));
    when(facts.ownDiff(task)).thenReturn(Optional.of("abc123"));
    when(facts.plan(task)).thenReturn("1. add the v3 route");

    assertThat(quotes.paths(task)).contains(List.of("A.java"));
    assertThat(quotes.ownDiff(task)).contains("abc123");
    assertThat(quotes.planFile(task)).isEqualTo("1. add the v3 route");
  }
}
