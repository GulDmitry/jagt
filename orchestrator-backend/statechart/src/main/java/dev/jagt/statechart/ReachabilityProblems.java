package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

final class ReachabilityProblems {

  private ReachabilityProblems() {}

  static <E, F> List<String> of(Region<E, F> region, List<Transition<E, F>> own) {
    Set<Enum<?>> reached = reachable(region, own);
    return region.states().stream()
        .flatMap(state ->
            Stream.of(
                leafWithoutExit(region, own, state)
                    ? "state " + region.name() + "." + state.name() + " has no way out"
                    : "",
                reached.contains(state)
                    ? ""
                    : "state " + region.name() + "." + state.name() + " is unreachable"))
        .filter(problem -> !problem.isEmpty())
        .toList();
  }

  private static <E, F> boolean leafWithoutExit(
      Region<E, F> region, List<Transition<E, F>> own, Enum<?> state) {
    return !region.finals().contains(state)
        && !region.tree().isCompound(state)
        && !region.tree().isChoice(state)
        && region.tree().lineage(state).stream()
            .noneMatch(level -> own.stream().anyMatch(t -> t.source() == level));
  }

  private static <E, F> Set<Enum<?>> reachable(Region<E, F> region, List<Transition<E, F>> own) {
    Set<Enum<?>> reached = new LinkedHashSet<>(region.tree().entered(region.initial()));
    List<Enum<?>> frontier = new ArrayList<>(reached);
    while (!frontier.isEmpty()) {
      Enum<?> state = frontier.removeFirst();
      own.stream()
          .filter(t -> t.source() == state)
          .flatMap(t -> targets(region, t).stream())
          .filter(reached::add)
          .forEach(frontier::add);
      if (region.tree().isChoice(state)) {
        region.tree().choice(state).targets().stream()
            .flatMap(target -> region.tree().entered(target).stream())
            .filter(reached::add)
            .forEach(frontier::add);
      }
    }
    return reached;
  }

  private static <E, F> List<Enum<?>> targets(Region<E, F> region, Transition<E, F> t) {
    List<Enum<?>> reached = new ArrayList<>(region.tree().entered(t.target()));
    if (t.goal().via().isPresent()) {
      region.states().stream()
          .filter(state -> region.tree().inside(state, t.target()))
          .forEach(reached::add);
    }
    return reached;
  }
}
