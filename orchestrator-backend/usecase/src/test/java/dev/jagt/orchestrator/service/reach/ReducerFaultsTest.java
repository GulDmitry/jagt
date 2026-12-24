package dev.jagt.orchestrator.service.reach;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.flow.InvariantBreak;
import dev.jagt.orchestrator.flow.Unclassified;
import dev.jagt.orchestrator.testing.FakeLogCapture;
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

  @Test
  void logsAnErrorNamingTheMoveThatBrokeAnInvariant() {
    ReducerFaults faults = new ReducerFaults(new ReachLedger());

    try (FakeLogCapture log = new FakeLogCapture(ReducerFaults.class)) {
      faults.violated(new InvariantBreak("S5", "Ticked", "ABC-42", "a tick lands a stopped task"));

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getMessage()).isEqualTo("reducer invariant broken");
            assertThat(event.getKeyValuePairs())
                .extracting(pair -> pair.key, pair -> pair.value)
                .contains(tuple("kind", "Ticked"), tuple("key", "S5"));
          });
    }
  }
}
