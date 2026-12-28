package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Round;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import org.junit.jupiter.api.Test;

class PanelRoundsTest {

  private final TaskState task =
      TaskStateBuilder.of("proj", "/w", TaskStatus.REVIEW_PENDING).build();
  private final QuotedRound read =
      new QuotedRound(
          "",
          "",
          """
          diff --git a/src/Main.java b/src/Main.java
          +class Main {}
          diff --git a/docs/guide.md b/docs/guide.md
          +guide
          """,
          "",
          List.of(),
          "");

  @Test
  void tellsRoleReadingOnlyItsPathsThatTheRestIsNotQuoted() {
    PanelRole docs = new PanelRole("docs", "q", "", List.of("docs/**"), "");

    List<Round> rounds = PanelRounds.of("shared", "scope", "ABC-1", task, read, List.of(docs), "m");

    assertThat(rounds.getFirst().shared()).endsWith(RoleDiffs.SCOPED);
  }

  @Test
  void tellsRoleReadingTheWholeDiffNothingAboutScope() {
    PanelRole all = new PanelRole("all", "q", "", List.of(), "");

    List<Round> rounds = PanelRounds.of("shared", "scope", "ABC-1", task, read, List.of(all), "m");

    assertThat(rounds.getFirst().shared()).doesNotContain(RoleDiffs.SCOPED);
  }

  @Test
  void asksEachRoleOnTheModelItNamesElseTheInheritedOne() {
    PanelRole named = new PanelRole("named", "q", "opus", List.of(), "");
    PanelRole plain = new PanelRole("plain", "q", "", List.of(), "");

    List<Round> rounds =
        PanelRounds.of("shared", "scope", "ABC-1", task, read, List.of(named, plain), "inherited");

    assertThat(rounds).extracting(Round::model).containsExactly("opus", "inherited");
  }
}
