package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class Validation {

  private Validation() {}

  static <E, X, F> List<String> problems(
      List<String> names,
      List<Region<E, F>> regions,
      List<Datum<X>> data,
      List<Transition<E, F>> transitions) {
    List<String> problems = new ArrayList<>();
    names.stream()
        .distinct()
        .filter(name -> Collections.frequency(names, name) > 1)
        .forEach(name -> problems.add("region " + name + " is declared more than once"));
    Set<String> regionNames = new LinkedHashSet<>(regions.stream().map(Region::name).toList());
    Set<String> datumNames = new LinkedHashSet<>(data.stream().map(Datum::name).toList());
    transitions.stream()
        .map(Transition::region)
        .distinct()
        .filter(name -> !regionNames.contains(name))
        .forEach(name ->
            problems.add(
                datumNames.contains(name)
                    ? "datum " + name + " has a transition"
                    : "transition on unknown region " + name));
    regions.forEach(region -> problems.addAll(problemsOf(region, transitions)));
    problems.addAll(parallelProblems(regions));
    return problems;
  }

  private static <E, F> List<String> parallelProblems(List<Region<E, F>> regions) {
    List<String> problems = new ArrayList<>();
    Set<String> known = new LinkedHashSet<>(regions.stream().map(Region::name).toList());
    List<String> claimed = new ArrayList<>();
    for (Region<E, F> region : regions) {
      Tree<F> tree = region.tree();
      tree.parallels()
          .forEach((state, owned) ->
              checkParallel(region, tree, state, owned, known, problems, claimed));
    }
    claimed.stream()
        .distinct()
        .filter(name -> Collections.frequency(claimed, name) > 1)
        .forEach(name -> problems.add("region " + name + " belongs to more than one parallel"));
    regions.stream()
        .filter(region -> ownsItself(regions, region.name()))
        .forEach(region -> problems.add("region " + region.name() + " is inside itself"));
    return problems;
  }

  private static <E, F> void checkParallel(
      Region<E, F> region,
      Tree<F> tree,
      Enum<?> state,
      List<String> owned,
      Set<String> known,
      List<String> problems,
      List<String> claimed) {
    String where = region.name() + "." + state.name();
    if (owned.isEmpty()) {
      problems.add("parallel " + where + " has no region");
    }
    if (tree.isCompound(state) || tree.isChoice(state) || region.finals().contains(state)) {
      problems.add("parallel " + where + " is compound, a choice or final");
    }
    owned.stream()
        .filter(name -> !known.contains(name))
        .forEach(name -> problems.add("parallel " + where + " has unknown region " + name));
    claimed.addAll(owned);
  }

  private static <E, F> boolean ownsItself(List<Region<E, F>> regions, String start) {
    Set<String> seen = new LinkedHashSet<>();
    List<String> frontier = new ArrayList<>(List.of(start));
    while (!frontier.isEmpty()) {
      String next = frontier.removeFirst();
      regions.stream()
          .filter(region -> region.name().equals(next))
          .flatMap(region -> region.tree().parallels().values().stream())
          .flatMap(List::stream)
          .filter(seen::add)
          .forEach(frontier::add);
    }
    return seen.contains(start);
  }

  private static <E, F> List<String> problemsOf(
      Region<E, F> region, List<Transition<E, F>> transitions) {
    List<Transition<E, F>> own =
        transitions.stream().filter(t -> t.region().equals(region.name())).toList();
    List<String> problems = new ArrayList<>(StructureProblems.tree(region));
    problems.addAll(StructureProblems.history(region, own));
    problems.addAll(ChoiceProblems.of(region, own));
    problems.addAll(ReachabilityProblems.of(region, own));
    return problems;
  }
}
