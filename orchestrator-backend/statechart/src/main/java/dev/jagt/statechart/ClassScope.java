package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

final class ClassScope<E, F> {

  private final Set<Class<?>> kinds;
  private final Map<Class<?>, Set<String>> scope;
  private final Map<Class<?>, String> owners;
  private final Set<Class<?>> bookkept;
  private final List<Region<E, F>> regions;

  ClassScope(
      Set<Class<?>> kinds,
      Map<Class<?>, Set<String>> scope,
      Map<Class<?>, String> owners,
      Set<Class<?>> bookkept,
      List<Region<E, F>> regions) {
    this.kinds = kinds;
    this.scope = scope;
    this.owners = owners;
    this.bookkept = bookkept;
    this.regions = regions;
  }

  boolean addressed(Class<?> kind, String region) {
    return scope.getOrDefault(kind, Set.of()).contains(region);
  }

  List<Class<?>> sortedKinds() {
    return kinds.stream().sorted(Comparator.comparing(Class::getName)).toList();
  }

  List<String> problems() {
    List<String> problems = new ArrayList<>();
    Set<String> names = regions.stream().map(Region::name).collect(Collectors.toSet());
    owners.keySet().stream()
        .filter(kind -> !kinds.contains(kind))
        .forEach(kind -> problems.add("move " + kind.getSimpleName() + " is not a kind of move"));
    scope.forEach((kind, to) -> checkScope(kind, to, names, problems));
    bookkept.stream()
        .sorted(Comparator.comparing(Class::getName))
        .forEach(kind -> checkBookkeeping(kind, problems));
    sortedKinds().stream()
        .filter(kind ->
            scope.getOrDefault(kind, Set.of()).isEmpty()
                && !owners.containsKey(kind)
                && !bookkept.contains(kind))
        .forEach(kind ->
            problems.add(
                "move "
                    + kind.getSimpleName()
                    + " is addressed to no region and owned by no role"));
    return problems;
  }

  private void checkBookkeeping(Class<?> kind, List<String> problems) {
    if (kinds.contains(kind)) {
      if (!scope.getOrDefault(kind, Set.of()).isEmpty() || owners.containsKey(kind)) {
        problems.add(
            "move " + kind.getSimpleName() + " is bookkeeping and also addressed or owned");
      }
    } else {
      problems.add("move " + kind.getSimpleName() + " is not a kind of move");
    }
  }

  private void checkScope(Class<?> kind, Set<String> to, Set<String> names, List<String> problems) {
    if (!kinds.contains(kind)) {
      problems.add("move " + kind.getSimpleName() + " is not a kind of move");
    }
    to.stream()
        .filter(name -> !names.contains(name))
        .sorted()
        .forEach(name ->
            problems.add(
                "move " + kind.getSimpleName() + " is addressed to unknown region " + name));
  }
}
