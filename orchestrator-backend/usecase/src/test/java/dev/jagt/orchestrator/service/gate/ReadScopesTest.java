package dev.jagt.orchestrator.service.gate;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ReadScopesTest {

  @Test
  void cutsCallWhoseArgumentsRunPastTwoHundredCharacters() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of(), false));

    scopes.hear("f1", "mcp__acme__search", "x".repeat(300));

    assertThat(scopes.heard("f1")).singleElement().asString().hasSize(201).endsWith("x…");
  }

  @Test
  void keepsCallWhoseArgumentsAreExactlyTwoHundredCharacters() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of(), false));

    scopes.hear("f1", "t", "x".repeat(198));

    assertThat(scopes.heard("f1")).singleElement().asString().hasSize(200).doesNotEndWith("…");
  }

  @Test
  void keepsAtMostFiftyCallsOfRun() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of(), false));

    IntStream.range(0, 51).forEach(call -> scopes.hear("f1", "tool", call));

    assertThat(scopes.heard("f1")).hasSize(50).doesNotContain("tool 50");
  }

  @Test
  void holdsFenceRefusedOnlyOnceToolWasRefusedUnderIt() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of(), false));
    scopes.open("f2", new ReadScope(List.of(), List.of(), false));
    scopes.ask("f1");

    scopes.refuse("f1");

    assertThat(scopes.refusals("f1")).isEqualTo(1);
    assertThat(scopes.refusals("f2")).isZero();
  }

  @Test
  void countsEachToolRefusedUnderFenceApartFromAnotherFences() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of(), false));
    scopes.open("f2", new ReadScope(List.of(), List.of(), false));

    scopes.refuse("f1");
    scopes.refuse("f1");
    scopes.refuse("f2");

    assertThat(scopes.refusals("f1")).isEqualTo(2);
    assertThat(scopes.refusals("f2")).isEqualTo(1);
  }

  @Test
  void handsOutTheScopeOpenedUnderFenceAndCountsTheAsk() {
    ReadScopes scopes = new ReadScopes();
    ReadScope scope = new ReadScope(List.of(), List.of("Read"), false);
    scopes.open("f1", scope);

    assertThat(scopes.ask("f1")).contains(scope);
    assertThat(scopes.close("f1")).isTrue();
  }

  @Test
  void reportsFenceNobodyAskedUnderAsOneWhoseHookNeverRan() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of("Read"), false));

    assertThat(scopes.close("f1")).isFalse();
  }

  @Test
  void handsOutNoScopeForFenceThatWasNeverOpened() {
    ReadScopes scopes = new ReadScopes();

    assertThat(scopes.ask("unknown")).isEmpty();
    assertThat(scopes.ask(null)).isEmpty();
  }

  @Test
  void forgetsTheCallsOfClosedRun() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of(), false));
    scopes.hear("f1", "tool", "{}");

    scopes.close("f1");

    assertThat(scopes.heard("f1")).isEmpty();
  }

  @Test
  void keepsNoCallOfRunAlreadyOver() {
    ReadScopes scopes = new ReadScopes();

    scopes.hear("gone", "mcp__acme__get_issue", "{}");

    assertThat(scopes.heard("gone")).isEmpty();
  }
}
