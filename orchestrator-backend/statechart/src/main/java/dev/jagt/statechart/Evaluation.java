package dev.jagt.statechart;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class Evaluation<E, X, F> {

  private final Regions<E, F> regions;
  private final List<Datum<X>> data;

  Evaluation(Regions<E, F> regions, List<Datum<X>> data) {
    this.regions = regions;
    this.data = data;
  }

  Active active(Configuration config, X dataModel, Map<String, Enum<?>> computed) {
    return active(config, dataModel, computed, Map.of());
  }

  Active active(
      Configuration config,
      X dataModel,
      Map<String, Enum<?>> computed,
      Map<String, Set<Enum<?>>> exited) {
    return new Active(
        name ->
            config.find(name).orElseThrow(() -> new IllegalArgumentException("no region " + name)),
        (name, state) ->
            !exited.getOrDefault(name, Set.of()).contains(state) && within(config, name, state),
        name -> datum(dataModel, name, computed));
  }

  private boolean within(Configuration config, String name, Enum<?> state) {
    Region<E, F> region = regions.byName(name);
    return config
        .find(name)
        .filter(leaf -> region.tree().lineage(leaf).contains(state))
        .isPresent();
  }

  private Enum<?> datum(X dataModel, String name, Map<String, Enum<?>> computed) {
    return computed.computeIfAbsent(
        name,
        key ->
            data.stream()
                .filter(d -> d.name().equals(key))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no datum " + key))
                .compute()
                .apply(dataModel));
  }
}
