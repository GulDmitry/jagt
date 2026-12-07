package dev.jagt.statechart;

import java.util.function.Function;

public final class ActionSection<E, X, F> {

  private final StatechartBuilder<E, X, F> builder;
  private final Function<String, RegionDecls<E, F>> decls;

  ActionSection(StatechartBuilder<E, X, F> builder, Function<String, RegionDecls<E, F>> decls) {
    this.builder = builder;
    this.decls = decls;
  }

  public <S extends Enum<S>> StatechartBuilder<E, X, F> onExit(RegionId<S> id, S state, F effect) {
    decls.apply(id.name()).exit(state, effect);
    return builder;
  }

  public <S extends Enum<S>> StatechartBuilder<E, X, F> onEntry(RegionId<S> id, S state, F effect) {
    decls.apply(id.name()).entry(state, effect);
    return builder;
  }

  /**
   * A do-activity as data: {@code start} is an entry effect of {@code state}, {@code stop} its exit
   * effect.
   */
  public <S extends Enum<S>> StatechartBuilder<E, X, F> doActivity(
      RegionId<S> id, S state, F start, F stop) {
    decls.apply(id.name()).entry(state, start);
    decls.apply(id.name()).exit(state, stop);
    return builder;
  }

  /** Entering {@code state} raises {@code event} on the internal queue, after its entry effects. */
  public <S extends Enum<S>> StatechartBuilder<E, X, F> raiseOnEntry(
      RegionId<S> id, S state, E event) {
    decls.apply(id.name()).entryRaise(state, event);
    return builder;
  }
}
