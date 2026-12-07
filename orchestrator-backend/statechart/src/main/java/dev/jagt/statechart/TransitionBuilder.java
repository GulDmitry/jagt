package dev.jagt.statechart;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

public final class TransitionBuilder<E, X, F, S extends Enum<S>> {

  private final StatechartBuilder<E, X, F> chart;
  private final S source;
  private final EdgeDraft<E, F, S> draft;

  TransitionBuilder(
      StatechartBuilder<E, X, F> chart,
      String region,
      S source,
      Transition.Trigger<E> trigger,
      int group) {
    this.chart = chart;
    this.source = source;
    this.draft = new EdgeDraft<>(region, source, trigger, group, chart::add);
  }

  /** Not for an eventless transition, which has no event to read: use {@link #whenActive}. */
  public TransitionBuilder<E, X, F, S> when(Guard<E> allowed) {
    draft.requireEvent("when");
    draft.gate((active, event) -> allowed.allows(active, event.orElseThrow()));
    return this;
  }

  /**
   * A guard that reads the configuration and data model alone; the only one an eventless transition
   * has.
   */
  public TransitionBuilder<E, X, F, S> whenActive(Predicate<Active> allowed) {
    draft.gate((active, _) -> allowed.test(active));
    return this;
  }

  public TransitionBuilder<E, X, F, S> emit(F effect) {
    draft.effect(_ -> effect);
    return this;
  }

  public TransitionBuilder<E, X, F, S> emitFor(Function<E, F> effect) {
    draft.requireEvent("emitFor");
    draft.effect(event -> effect.apply(event.orElseThrow()));
    return this;
  }

  public TransitionBuilder<E, X, F, S> raise(E event) {
    draft.raise(event);
    return this;
  }

  public StatechartBuilder<E, X, F> to(S target) {
    draft.finish(Transition.Goal.to(target), Transition.Type.EXTERNAL);
    return chart;
  }

  /** Enters {@code compound} as its {@code kind} history pseudostate remembers it. */
  public StatechartBuilder<E, X, F> toHistory(S compound, History kind) {
    draft.finish(new Transition.Goal(compound, Optional.of(kind)), Transition.Type.EXTERNAL);
    return chart;
  }

  /**
   * An internal transition to a descendant of a compound source: the source stays entered. Any
   * other source or target behaves as {@link #to}.
   */
  public StatechartBuilder<E, X, F> within(S target) {
    if (target == source) {
      return to(target);
    }
    draft.finish(Transition.Goal.to(target), Transition.Type.INTERNAL);
    return chart;
  }

  void leadsTo(S target) {
    if (source == target) {
      internal();
    } else {
      to(target);
    }
  }

  /**
   * An internal transition: the transition's effects and raises run, the state is neither exited
   * nor entered.
   */
  public StatechartBuilder<E, X, F> internal() {
    draft.finish(Transition.Goal.to(source), Transition.Type.INTERNAL);
    return chart;
  }
}
