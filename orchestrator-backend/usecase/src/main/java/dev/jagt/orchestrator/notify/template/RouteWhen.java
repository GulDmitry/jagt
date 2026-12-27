package dev.jagt.orchestrator.notify.template;

import dev.jagt.orchestrator.notify.template.sphere.Values;
import java.util.Map;
import java.util.Optional;

/**
 * A route's {@code when:} entries read against placeholder values. A value jagt cannot read, and a
 * name it does not declare, hold nothing: no entry is true of them.
 */
public final class RouteWhen {

  static final String PRESENT = "present";
  static final String ABSENT = "absent";

  private RouteWhen() {}

  public static boolean holds(Map<String, String> when, Values values) {
    return when.entrySet().stream()
        .allMatch(entry -> holds(entry.getValue(), values.of(entry.getKey())));
  }

  private static boolean holds(String wanted, Optional<String> value) {
    if (value.isEmpty()) {
      return false;
    }
    if (PRESENT.equals(wanted)) {
      return !value.get().isBlank();
    }
    if (ABSENT.equals(wanted)) {
      return value.get().isBlank();
    }
    return wanted.equals(value.get());
  }
}
