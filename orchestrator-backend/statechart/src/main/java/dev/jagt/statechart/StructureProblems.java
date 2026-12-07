package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.List;

final class StructureProblems {

  private StructureProblems() {}

  static <E, F> List<String> tree(Region<E, F> region) {
    Tree<F> tree = region.tree();
    List<String> problems = new ArrayList<>();
    tree.initials()
        .forEach((parent, initial) -> checkInitial(region, tree, parent, initial, problems));
    tree.children().values().stream()
        .flatMap(List::stream)
        .distinct()
        .filter(
            kid -> tree.children().values().stream().filter(kids -> kids.contains(kid)).count() > 1)
        .forEach(kid ->
            problems.add(
                "state " + region.name() + "." + kid.name() + " has more than one parent"));
    region.states().stream()
        .filter(tree::cyclic)
        .forEach(state ->
            problems.add("state " + region.name() + "." + state.name() + " is its own ancestor"));
    return problems;
  }

  private static <E, F> void checkInitial(
      Region<E, F> region, Tree<F> tree, Enum<?> parent, Enum<?> initial, List<String> problems) {
    if (!tree.kids(parent).contains(initial)) {
      problems.add(
          "compound "
              + region.name()
              + "."
              + parent.name()
              + " has initial "
              + initial.name()
              + " that is not its child");
    }
  }

  static <E, F> List<String> history(Region<E, F> region, List<Transition<E, F>> own) {
    Tree<F> tree = region.tree();
    List<String> problems = new ArrayList<>();
    tree.histories().values().stream()
        .flatMap(List::stream)
        .forEach(history -> checkHistory(region, tree, history, problems));
    tree.histories()
        .forEach((compound, declared) -> {
          if (declared.stream().map(HistoryState::kind).distinct().count() < declared.size()) {
            problems.add(
                "history " + region.name() + "." + compound.name() + " is declared more than once");
          }
        });
    own.stream()
        .filter(t -> t.goal().via().isPresent())
        .filter(t -> tree.historyState(t.target(), t.goal().via().get()).isEmpty())
        .forEach(t ->
            problems.add("transition " + t.fired().describe() + " enters an undeclared history"));
    return problems;
  }

  private static <E, F> void checkHistory(
      Region<E, F> region, Tree<F> tree, HistoryState history, List<String> problems) {
    String where = region.name() + "." + history.compound().name();
    if (tree.isCompound(history.compound())) {
      if (!tree.inside(history.target(), history.compound())) {
        problems.add(
            "history "
                + where
                + " has default "
                + history.target().name()
                + " outside its compound");
      }
    } else {
      problems.add("history " + where + " is not on a compound state");
    }
  }
}
