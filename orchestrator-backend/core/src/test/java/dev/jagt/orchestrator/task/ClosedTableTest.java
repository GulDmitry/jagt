package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ClosedTableTest {

  @Test
  void refusesTableMissingRowOfItsDomain() {
    Map<DayOfWeek, String> oneRow = Map.of(DayOfWeek.MONDAY, "m");

    assertThatThrownBy(() -> ClosedTable.over(DayOfWeek.class, oneRow))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("TUESDAY");
  }

  @Test
  void returnsEveryRowOfFullTable() {
    Map<DayOfWeek, String> rows =
        Map.of(
            DayOfWeek.MONDAY, "1",
            DayOfWeek.TUESDAY, "2",
            DayOfWeek.WEDNESDAY, "3",
            DayOfWeek.THURSDAY, "4",
            DayOfWeek.FRIDAY, "5",
            DayOfWeek.SATURDAY, "6",
            DayOfWeek.SUNDAY, "7");

    Map<DayOfWeek, String> table = ClosedTable.over(DayOfWeek.class, rows);

    assertThat(table).containsExactlyInAnyOrderEntriesOf(rows);
    assertThat(ClosedTable.row(table, DayOfWeek.FRIDAY)).isEqualTo("5");
  }

  @Test
  void throwsWhenAskedForRowTheTableDoesNotHold() {
    Map<DayOfWeek, String> partial = Map.of(DayOfWeek.MONDAY, "m");

    assertThatThrownBy(() -> ClosedTable.row(partial, DayOfWeek.TUESDAY))
        .isInstanceOf(NullPointerException.class);
  }
}
