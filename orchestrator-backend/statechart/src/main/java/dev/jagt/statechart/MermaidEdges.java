package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

final class MermaidEdges {

  private static final int SHARED_GROUP = 2;

  private MermaidEdges() {}

  static <E, F> List<String> edges(Region<E, F> region, List<Transition<E, F>> transitions) {
    List<String> lines = new ArrayList<>();
    List<Transition<E, F>> own =
        transitions.stream().filter(t -> t.region().equals(region.name())).toList();
    Set<Integer> drawn = new HashSet<>();
    for (Transition<E, F> t : own) {
      List<Transition<E, F>> sharing =
          own.stream().filter(other -> t.group() > 0 && other.group() == t.group()).toList();
      if (sharing.size() < SHARED_GROUP) {
        lines.add(
            "        "
                + Mermaid.id(region, t.source())
                + " --> "
                + Mermaid.id(region, t.target())
                + " : "
                + label(t));
      } else if (drawn.add(t.group())) {
        String source = region.name() + "_from_" + t.group();
        boolean loops = sharing.stream().allMatch(m -> m.source() == m.target());
        lines.add("        state \"" + sources(region, sharing) + "\" as " + source);
        lines.add(
            "        "
                + source
                + " --> "
                + (loops ? source : Mermaid.id(region, t.target()))
                + " : "
                + label(t));
      }
    }
    return lines;
  }

  static <E, F> List<String> branchLines(Region<E, F> region, Enum<?> choice, Choice decided) {
    List<String> lines = new ArrayList<>();
    decided
        .branches()
        .forEach(branch ->
            lines.add(
                "        "
                    + Mermaid.id(region, choice)
                    + " --> "
                    + Mermaid.id(region, branch.target())
                    + " : [branch]"));
    decided
        .otherwise()
        .ifPresent(target ->
            lines.add(
                "        "
                    + Mermaid.id(region, choice)
                    + " --> "
                    + Mermaid.id(region, target)
                    + " : [otherwise]"));
    return lines;
  }

  private static <E, F> String sources(Region<E, F> region, List<Transition<E, F>> sharing) {
    Set<Enum<?>> from = sharing.stream().map(Transition::source).collect(Collectors.toSet());
    if (from.size() * 2 <= region.states().size()) {
      return sharing.stream().map(t -> t.source().name()).collect(Collectors.joining(", "));
    }
    String left =
        region.states().stream()
            .filter(state -> !from.contains(state))
            .map(Enum::name)
            .collect(Collectors.joining(", "));
    return left.isEmpty() ? "all" : "all but " + left;
  }

  private static String label(Transition<?, ?> t) {
    return t.goal()
        .via()
        .map(kind -> t.trigger().label() + " [" + kind + " history]")
        .orElse(t.trigger().label());
  }
}
