package dev.jagt.statechart;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class Regions<E, F> {

  private final List<Region<E, F>> members;

  Regions(List<Region<E, F>> regions) {
    members = regions;
  }

  List<Region<E, F>> list() {
    return members;
  }

  Region<E, F> byName(String name) {
    return members.stream()
        .filter(region -> region.name().equals(name))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("no region " + name));
  }

  Optional<Enclosing> enclosing(String name) {
    return members.stream()
        .flatMap(region ->
            region.tree().parallels().entrySet().stream()
                .filter(entry -> entry.getValue().contains(name))
                .map(entry -> new Enclosing(region.name(), entry.getKey())))
        .findFirst();
  }

  Configuration initial() {
    Map<String, Enum<?>> states = new LinkedHashMap<>();
    members.stream()
        .filter(region -> enclosing(region.name()).isEmpty())
        .forEach(r -> start(r, states));
    return new Configuration(states, Map.of());
  }

  boolean complete(Configuration config) {
    return members.stream()
        .filter(region -> enclosing(region.name()).isEmpty())
        .allMatch(region -> region.finals().contains(config.find(region.name()).orElseThrow()));
  }

  Set<Completed> doneParallels(Configuration config) {
    Set<Completed> done = new LinkedHashSet<>();
    for (Region<E, F> region : members) {
      Optional<Enum<?>> leaf = config.find(region.name());
      List<String> owned = leaf.map(region.tree()::regionsOf).orElse(List.of());
      if (!owned.isEmpty() && owned.stream().allMatch(name -> inFinal(config, name))) {
        done.add(new Completed.OfState(region.name(), leaf.orElseThrow().name()));
      }
    }
    return done;
  }

  Set<String> regionsUnder(Region<E, F> region, Enum<?> state) {
    Set<String> under = new LinkedHashSet<>();
    for (String name : region.tree().regionsOf(state)) {
      Region<E, F> sub = byName(name);
      under.add(name);
      sub.states().forEach(inner -> under.addAll(regionsUnder(sub, inner)));
    }
    return under;
  }

  private void start(Region<E, F> region, Map<String, Enum<?>> states) {
    Enum<?> leaf = region.startLeaf();
    states.put(region.name(), leaf);
    region.tree().regionsOf(leaf).forEach(name -> start(byName(name), states));
  }

  private boolean inFinal(Configuration config, String name) {
    return config.find(name).filter(byName(name).finals()::contains).isPresent();
  }

  record Enclosing(String region, Enum<?> state) {}
}
