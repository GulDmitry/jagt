package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class ClassDecls {

  private Optional<Class<?>> root = Optional.empty();
  private final Map<Class<?>, Set<String>> scope = new LinkedHashMap<>();
  private final List<Declared> declared = new ArrayList<>();
  private final Map<Class<?>, String> owners = new LinkedHashMap<>();
  private final Set<Class<?>> bookkept = new LinkedHashSet<>();

  void moves(Class<?> type) {
    root = Optional.of(type);
  }

  void addressed(Class<?> kind, List<String> regions) {
    scope.computeIfAbsent(kind, _ -> new LinkedHashSet<>()).addAll(regions);
  }

  void ownedByRole(Class<?> kind, String role) {
    owners.put(kind, role);
  }

  void bookkeeping(Class<?> kind) {
    bookkept.add(kind);
  }

  void declare(
      String region, Class<?> kind, Set<? extends Enum<?>> states, boolean refused, String text) {
    Declared one = new Declared(region, kind, Set.copyOf(states), refused, text);
    if (!declared.contains(one)) {
      declared.add(one);
    }
  }

  <E, F> Classes<E, F> of(List<Region<E, F>> regions, List<Transition<E, F>> transitions) {
    return new Classes<>(
        root.map(Classes::leaves).orElse(Set.of()),
        Map.copyOf(scope),
        Map.copyOf(owners),
        Set.copyOf(bookkept),
        List.copyOf(declared),
        regions,
        transitions);
  }

  record Declared(
      String region, Class<?> kind, Set<Enum<?>> states, boolean refused, String text) {}
}
