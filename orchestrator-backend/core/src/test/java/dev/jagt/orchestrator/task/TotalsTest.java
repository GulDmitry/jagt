package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class TotalsTest {

  private enum Colour {
    RED,
    GREEN
  }

  @Test
  void refusesTableMissingRowOfItsDomain() {
    assertThatThrownBy(() -> Totals.over(Colour.class, Map.of(Colour.RED, "r")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("GREEN");
  }

  @Test
  void returnsEveryRowOfFullTable() {
    Map<Colour, String> table =
        Totals.over(Colour.class, Map.of(Colour.RED, "r", Colour.GREEN, "g"));

    assertThat(table).containsOnly(Map.entry(Colour.RED, "r"), Map.entry(Colour.GREEN, "g"));
    assertThat(Totals.row(table, Colour.GREEN)).isEqualTo("g");
  }

  @Test
  void throwsWhenAskedForRowTheTableDoesNotHold() {
    Map<Colour, String> partial = Map.of(Colour.RED, "r");

    assertThatThrownBy(() -> Totals.row(partial, Colour.GREEN))
        .isInstanceOf(NullPointerException.class);
  }
}
