package dev.jagt.statechart;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

public final class StateSection<E, X, F> {

  private final StatechartBuilder<E, X, F> builder;
  private final List<StatechartBuilder.Pending> regions;
  private final List<Datum<X>> data;
  private final Function<String, RegionDecls<E, F>> decls;

  StateSection(
      StatechartBuilder<E, X, F> builder,
      List<StatechartBuilder.Pending> regions,
      List<Datum<X>> data,
      Function<String, RegionDecls<E, F>> decls) {
    this.builder = builder;
    this.regions = regions;
    this.data = data;
    this.decls = decls;
  }

  public <S extends Enum<S>> StatechartBuilder<E, X, F> region(RegionId<S> id, Set<S> finals) {
    return region(id, id.states().getEnumConstants()[0], finals);
  }

  public <S extends Enum<S>> StatechartBuilder<E, X, F> region(RegionId<S> id, S initial) {
    return region(id, initial, Set.of());
  }

  public <S extends Enum<S>> StatechartBuilder<E, X, F> region(
      RegionId<S> id, S initial, Set<S> finals) {
    regions.add(
        new StatechartBuilder.Pending(
            id.name(), id.states(), initial, new LinkedHashSet<>(finals)));
    return builder;
  }

  public <S extends Enum<S>> StatechartBuilder<E, X, F> datum(
      DataId<S> id, Function<X, S> compute) {
    data.add(new Datum<>(id.name(), compute));
    return builder;
  }

  /**
   * {@code state} is a choice pseudostate: a transition reaching it continues to the branch the
   * guards pick once the transition has left its exit set, so In() reads the configuration after
   * the exits, and {@code state} the one the microstep started from; it is never active.
   */
  public <S extends Enum<S>> ChoiceBuilder<E, X, F, S> choice(RegionId<S> id, S state) {
    RegionDecls<E, F> region = decls.apply(id.name());
    region.choice(state, Choice.undecided());
    return new ChoiceBuilder<>(builder, choice -> region.choice(state, choice));
  }

  /**
   * {@code state} is a parallel state: every region in {@code regions} is entered with it, at its
   * initial state, and exited with it, and it is done when each of them is in a final state. The
   * regions are active only while it is.
   */
  public <S extends Enum<S>> StatechartBuilder<E, X, F> parallel(
      RegionId<S> id, S state, RegionId<?>... regions) {
    decls.apply(id.name()).parallel(state, Stream.of(regions).map(RegionId::name).toList());
    return builder;
  }
}
