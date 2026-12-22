package dev.jagt.orchestrator.service.reach;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.InvariantBreak;
import dev.jagt.orchestrator.flow.Unclassified;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReducerFaultsTest {

  @Test
  void marksTheBoardHeadWithTheKindAndWhereItHasNoClass() {
    ReachLedger ledger = new ReachLedger();
    ReducerFaults faults = new ReducerFaults(ledger);

    faults.unclassified(
        new Unclassified("MergedByHost", List.of("request.OPEN", "checks.NONE"), false));

    assertThat(ledger.standing())
        .singleElement()
        .satisfies(lost -> {
          assertThat(lost.key()).isEqualTo("flow@MergedByHost");
          assertThat(lost.said()).contains("request.OPEN checks.NONE");
        });
  }

  @Test
  void marksTheBoardHeadWithTheInvariantAndTheMoveThatBrokeIt() {
    ReachLedger ledger = new ReachLedger();
    ReducerFaults faults = new ReducerFaults(ledger);

    faults.violated(new InvariantBreak("S5", "Ticked", "ABC-42", "a tick lands a stopped task"));

    assertThat(ledger.standing())
        .singleElement()
        .satisfies(lost -> {
          assertThat(lost.key()).isEqualTo("flow@S5 Ticked");
          assertThat(lost.said()).isEqualTo("a tick lands a stopped task");
        });
  }
}
