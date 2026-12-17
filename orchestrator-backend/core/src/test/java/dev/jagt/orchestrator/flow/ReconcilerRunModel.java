package dev.jagt.orchestrator.flow;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;

record ReconcilerRunModel(
    Map<ReconcilerWorldModel, @Nullable Arrival> reached,
    Map<ReconcilerWorldModel, ReconcilerWorldModel> silences,
    List<String> violations,
    Set<String> offTable) {

  int states() {
    return reached.size();
  }

  void violation(ReconcilerWorldModel at, String what, String move) {
    if (violations.size() < ReconcilerBoundsModel.SHOWN) {
      violations.add(what + " after " + move + " at " + describe(at) + path(at));
    }
  }

  String path(ReconcilerWorldModel at) {
    List<String> moves = new ArrayList<>();
    Arrival arrival = reached.get(at);
    while (arrival != null) {
      moves.addFirst(arrival.move());
      arrival = reached.get(arrival.from());
    }
    return " via " + moves;
  }

  static String describe(ReconcilerWorldModel at) {
    return at.status()
        + " with "
        + at.checks().name().toLowerCase(Locale.ROOT)
        + " checks, deploy targets "
        + at.targets()
        + ", beats "
        + at.beats().entrySet().stream()
            .map(beat -> beat.getKey().getClass().getSimpleName() + "=" + beat.getValue())
            .sorted()
            .toList()
        + ", deploy reds "
        + at.deployReds()
        + ", "
        + new TreeSet<>(
            at.chart().toPlain().entrySet().stream()
                .map(region -> region.getKey() + "=" + region.getValue())
                .toList());
  }

  record Arrival(ReconcilerWorldModel from, String move) {}
}
