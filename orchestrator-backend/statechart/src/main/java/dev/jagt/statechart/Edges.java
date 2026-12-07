package dev.jagt.statechart;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

final class Edges<E, F> {

  private final Map<String, Map<Enum<?>, List<Transition<E, F>>>> bySource;

  Edges(List<Transition<E, F>> transitions) {
    bySource =
        transitions.stream()
            .collect(
                Collectors.groupingBy(
                    Transition::region, Collectors.groupingBy(Transition::source)));
  }

  Optional<Transition<E, F>> select(
      Region<E, F> region, Enum<?> leaf, Active active, Optional<E> event) {
    return region.tree().lineage(leaf).stream()
        .map(level ->
            bySource.getOrDefault(region.name(), Map.of()).getOrDefault(level, List.of()).stream()
                .filter(t -> t.takes(level, event, active))
                .findFirst())
        .flatMap(Optional::stream)
        .findFirst();
  }
}
