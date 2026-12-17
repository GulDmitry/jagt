package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class ChoiceProblems {

  private ChoiceProblems() {}

  static <E, F> List<String> of(Region<E, F> region, List<Transition<E, F>> own) {
    Tree<F> tree = region.tree();
    List<String> problems = new ArrayList<>();
    tree.choices()
        .forEach((state, choice) -> checkChoice(region, tree, own, state, choice, problems));
    if (tree.isChoice(region.startLeaf())) {
      problems.add("choice " + region.name() + "." + region.startLeaf().name() + " is initial");
    }
    tree.histories().values().stream()
        .flatMap(List::stream)
        .filter(history -> tree.isChoice(tree.leaf(history.target())))
        .forEach(history ->
            problems.add(
                "choice "
                    + region.name()
                    + "."
                    + tree.leaf(history.target()).name()
                    + " is the default of a history"));
    return problems;
  }

  private static <E, F> void checkChoice(
      Region<E, F> region,
      Tree<F> tree,
      List<Transition<E, F>> own,
      Enum<?> state,
      Choice choice,
      List<String> problems) {
    String where = region.name() + "." + state.name();
    if (choice.otherwise().isEmpty()) {
      problems.add("choice " + where + " has no otherwise");
    }
    if (own.stream().anyMatch(t -> t.source() == state)) {
      problems.add("choice " + where + " has a transition");
    }
    if (region.finals().contains(state)) {
      problems.add("choice " + where + " is final");
    }
    if (choiceCycle(tree, state)) {
      problems.add("choice " + where + " leads back to itself");
    }
  }

  private static <F> boolean choiceCycle(Tree<F> tree, Enum<?> start) {
    Set<Enum<?>> seen = new LinkedHashSet<>();
    List<Enum<?>> frontier = new ArrayList<>(List.of(start));
    while (!frontier.isEmpty()) {
      Enum<?> next = frontier.removeFirst();
      if (tree.isChoice(next)) {
        tree.choice(next).targets().stream()
            .map(tree::leaf)
            .forEach(leaf -> {
              if (seen.add(leaf)) {
                frontier.add(leaf);
              }
            });
      }
    }
    return seen.contains(start);
  }
}
