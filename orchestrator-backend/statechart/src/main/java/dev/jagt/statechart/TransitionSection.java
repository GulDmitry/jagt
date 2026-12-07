package dev.jagt.statechart;

import java.util.Set;
import java.util.function.Predicate;

public final class TransitionSection<E, X, F> {

  private final StatechartBuilder<E, X, F> builder;

  TransitionSection(StatechartBuilder<E, X, F> builder) {
    this.builder = builder;
  }

  public <S extends Enum<S>> TransitionBuilder<E, X, F, S> on(
      RegionId<S> id, S from, Class<? extends E> type) {
    return new TransitionBuilder<>(
        builder,
        id.name(),
        from,
        new Transition.Trigger<>(type.getSimpleName(), type::isInstance, false, Set.of(type)),
        0);
  }

  /**
   * An eventless transition, taken whenever its guard allows once the macrostep's event is spent;
   * it has no event to read, so only {@code whenActive} guards it and only {@code emit} acts.
   */
  public <S extends Enum<S>> TransitionBuilder<E, X, F, S> always(RegionId<S> id, S from) {
    return new TransitionBuilder<>(
        // Never evaluated: an eventless trigger fires on no event whatever the predicate says.
        builder,
        id.name(),
        from,
        new Transition.Trigger<>("always", _ -> false, true, Set.of()),
        0);
  }

  public <S extends Enum<S>> TransitionBuilder<E, X, F, S> onMatching(
      RegionId<S> id, S from, String label, Predicate<E> matches) {
    return new TransitionBuilder<>(
        builder, id.name(), from, new Transition.Trigger<>(label, matches, false, Set.of()), 0);
  }

  /**
   * As above, for a move of {@code kind}: where the chart declares {@link ClassSection#moves}, only
   * a transition naming its kind counts as taking it.
   */
  public <S extends Enum<S>> TransitionBuilder<E, X, F, S> onMatching(
      RegionId<S> id, S from, Class<? extends E> kind, String label, Predicate<E> matches) {
    return new TransitionBuilder<>(
        builder, id.name(), from, new Transition.Trigger<>(label, matches, false, Set.of(kind)), 0);
  }

  /**
   * As above, for a predicate that takes several kinds of move; a kind that is not a leaf of {@link
   * ClassSection#moves} stands for each leaf under it.
   */
  public <S extends Enum<S>> TransitionBuilder<E, X, F, S> onMatchingAny(
      RegionId<S> id, S from, Set<Class<? extends E>> kinds, String label, Predicate<E> matches) {
    return new TransitionBuilder<>(
        builder,
        id.name(),
        from,
        new Transition.Trigger<>(label, matches, false, Set.<Class<?>>copyOf(kinds)),
        0);
  }
}
