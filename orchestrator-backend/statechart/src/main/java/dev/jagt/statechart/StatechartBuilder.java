package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

public final class StatechartBuilder<E, X, F> {

  private final List<Pending> regions = new ArrayList<>();
  private final List<Datum<X>> data = new ArrayList<>();
  private final DeclRegistry<E, F> decls = new DeclRegistry<>();
  private final List<Transition<E, F>> transitions = new ArrayList<>();
  private final ClassDecls classes = new ClassDecls();
  private int ceiling = Statechart.DEFAULT_CEILING;
  private Optional<Function<Completed, E>> completion = Optional.empty();

  private final StateSection<E, X, F> states = new StateSection<>(this, regions, data, decls::of);
  private final CompoundSection<E, X, F> compounds = new CompoundSection<>(this, decls::of);
  private final TransitionGroupSection<E, X, F> groups = new TransitionGroupSection<>(this);
  private final ActionSection<E, X, F> actions = new ActionSection<>(this, decls::of);
  private final TransitionSection<E, X, F> transitionSection = new TransitionSection<>(this);
  private final ClassSection<E, X, F> classSection = new ClassSection<>(this, classes);

  StatechartBuilder() {}

  public StateSection<E, X, F> states() {
    return states;
  }

  public CompoundSection<E, X, F> compounds() {
    return compounds;
  }

  public TransitionGroupSection<E, X, F> groups() {
    return groups;
  }

  public ActionSection<E, X, F> actions() {
    return actions;
  }

  public TransitionSection<E, X, F> transitions() {
    return transitionSection;
  }

  public ClassSection<E, X, F> classes() {
    return classSection;
  }

  /** Entering a final child raises the event the factory builds for its parent. */
  public StatechartBuilder<E, X, F> completion(Function<Completed, E> factory) {
    completion = Optional.of(factory);
    return this;
  }

  /**
   * At most {@code microsteps} follow-up microsteps, internal events and eventless, per macrostep.
   */
  public StatechartBuilder<E, X, F> raiseCeiling(int microsteps) {
    ceiling = microsteps;
    return this;
  }

  public Statechart<E, X, F> build() {
    List<Region<E, F>> built =
        regions.stream()
            .map(region ->
                decls
                    .of(region.name())
                    .regionOf(region.name(), region.type(), region.initial(), region.finals()))
            .toList();
    List<String> names = new ArrayList<>(regions.stream().map(Pending::name).toList());
    data.forEach(datum -> names.add(datum.name()));
    List<String> problems = Validation.problems(names, built, data, transitions);
    Classes<E, F> classed = classes.of(built, transitions);
    problems.addAll(classed.problems());
    if (!problems.isEmpty()) {
      throw new StatechartInvalid(problems);
    }
    return new Statechart<>(
        built, List.copyOf(data), List.copyOf(transitions), ceiling, completion, classed);
  }

  void add(Transition<E, F> transition) {
    transitions.add(transition);
  }

  record Pending(
      String name, Class<? extends Enum<?>> type, Enum<?> initial, Set<Enum<?>> finals) {}
}
