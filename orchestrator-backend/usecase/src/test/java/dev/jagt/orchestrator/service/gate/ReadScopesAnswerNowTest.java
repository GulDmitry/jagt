package dev.jagt.orchestrator.service.gate;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ReadScopesAnswerNowTest {

  @Test
  void tellsTheRunToAnswerNowOnceOnTheCallReachingTheCount() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of(), false));
    scopes.answerNowAfter("f1", 2);

    scopes.hear("f1", "tool", 1);
    boolean first = scopes.answerNow("f1");
    scopes.hear("f1", "tool", 2);
    boolean second = scopes.answerNow("f1");
    scopes.hear("f1", "tool", 3);
    boolean third = scopes.answerNow("f1");

    assertThat(List.of(first, second, third)).containsExactly(false, true, false);
  }

  @Test
  void neverTellsRunToAnswerNowWhereNoCountWasSet() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of(), false));

    IntStream.range(0, 20).forEach(call -> scopes.hear("f1", "tool", call));

    assertThat(scopes.answerNow("f1")).isFalse();
  }

  @Test
  void forgetsTheCountOnceTheFenceCloses() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of(), false));
    scopes.answerNowAfter("f1", 1);
    scopes.close("f1");
    scopes.open("f1", new ReadScope(List.of(), List.of(), false));
    scopes.hear("f1", "tool", 1);

    assertThat(scopes.answerNow("f1")).isFalse();
  }
}
