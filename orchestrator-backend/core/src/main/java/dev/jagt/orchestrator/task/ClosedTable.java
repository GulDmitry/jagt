package dev.jagt.orchestrator.task;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** A table over a closed domain: one row per constant, so a new constant fails at load. */
public final class ClosedTable {

  private ClosedTable() {}

  public static <E extends Enum<E>, V> Map<E, V> over(Class<E> domain, Map<E, V> rows) {
    Set<E> missing = EnumSet.allOf(domain);
    missing.removeAll(rows.keySet());
    if (!missing.isEmpty()) {
      throw new IllegalStateException("no row for " + missing);
    }
    return Collections.unmodifiableMap(new EnumMap<>(rows));
  }

  public static <E extends Enum<E>, V> V row(Map<E, V> table, E key) {
    return Objects.requireNonNull(table.get(key));
  }
}
