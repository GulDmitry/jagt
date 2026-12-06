package dev.jagt.orchestrator.flow;

import dev.jagt.statechart.Configuration;
import dev.jagt.statechart.Fired;
import dev.jagt.statechart.Macrostep;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

final class ChartWalkTraceModel {

  private ChartWalkTraceModel() {}

  static boolean learns(
      Configuration at, Macrostep<TaskEffect> step, Set<String> fired, Set<String> placed) {
    boolean novel = false;
    for (Fired f : step.fired()) {
      novel |= fired.add(label(f));
    }
    return placed.addAll(placements(at, step.configuration())) || novel;
  }

  private static Set<String> placements(Configuration before, Configuration after) {
    Map<String, String> was = before.toPlain();
    Map<String, String> plain = after.toPlain();
    String lifecycle = Objects.requireNonNull(plain.get("lifecycle"));
    String turn = Objects.requireNonNull(plain.get("turn"));
    Set<String> placed = new HashSet<>();
    plain.forEach((region, state) -> {
      if (!state.equals(was.get(region))) {
        placed.add(String.join("|", lifecycle, region, state));
        placed.add(String.join("|", lifecycle, turn, region, state));
      }
    });
    return placed;
  }

  private static String label(Fired fired) {
    return String.join("|", fired.region(), fired.source(), fired.target(), fired.trigger());
  }
}
