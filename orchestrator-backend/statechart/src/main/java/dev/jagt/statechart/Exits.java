package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Exits<E, F> {

  private final Regions<E, F> regions;
  private final MacrostepRun<E, F> run;

  Exits(Regions<E, F> regions, MacrostepRun<E, F> run) {
    this.regions = regions;
    this.run = run;
  }

  List<Exited<E, F>> of(List<Taken<E, F>> taken) {
    List<Exited<E, F>> all = new ArrayList<>();
    for (Taken<E, F> t : taken) {
      Enum<?> leaf = run.config().find(t.region().name()).orElseThrow();
      for (Enum<?> state : t.move().exits()) {
        regionsOf(t.region(), state, all);
        all.add(new Exited<>(t.region(), state, leaf));
      }
    }
    return all;
  }

  void leave(List<Exited<E, F>> exited, List<Taken<E, F>> taken) {
    Set<String> acting = new HashSet<>();
    taken.forEach(t -> acting.add(t.region().name()));
    for (Exited<E, F> x : exited) {
      String name = x.region().name();
      x.region()
          .tree()
          .historiesOf(x.state())
          .forEach(history -> run.moveTo(run.config().remembering(history.key(name), x.leaf())));
      if (!acting.contains(name)) {
        run.moveTo(run.config().without(name));
      }
    }
  }

  private void regionsOf(Region<E, F> region, Enum<?> state, List<Exited<E, F>> all) {
    for (String name : region.tree().regionsOf(state).reversed()) {
      Region<E, F> sub = regions.byName(name);
      Enum<?> leaf = run.config().find(name).orElseThrow();
      for (Enum<?> inner : sub.tree().lineage(leaf)) {
        regionsOf(sub, inner, all);
        all.add(new Exited<>(sub, inner, leaf));
      }
    }
  }

  record Exited<E, F>(Region<E, F> region, Enum<?> state, Enum<?> leaf) {}
}
