package dev.jagt.statechart;

import java.util.Set;
import java.util.function.Predicate;

public final class TransitionGroupSection<E, X, F> {

  private final StatechartBuilder<E, X, F> builder;
  private int groups;

  TransitionGroupSection(StatechartBuilder<E, X, F> builder) {
    this.builder = builder;
  }

  /**
   * One transition declared from every state in {@code from}, drawn as a single labelled transition
   * from the set.
   */
  public <S extends Enum<S>> TransitionSetBuilder<E, X, F, S> onMatching(
      RegionId<S> id, Set<S> from, String label, Predicate<E> matches) {
    groups++;
    int group = groups;
    return new TransitionSetBuilder<>(
        builder,
        from.stream()
            .sorted()
            .map(state ->
                new TransitionBuilder<>(
                    builder,
                    id.name(),
                    state,
                    new Transition.Trigger<>(label, matches, false, Set.of()),
                    group))
            .toList());
  }

  /** As above, for a move of {@code kind}. */
  public <S extends Enum<S>> TransitionSetBuilder<E, X, F, S> onMatching(
      RegionId<S> id, Set<S> from, Class<? extends E> kind, String label, Predicate<E> matches) {
    groups++;
    int group = groups;
    return new TransitionSetBuilder<>(
        builder,
        from.stream()
            .sorted()
            .map(state ->
                new TransitionBuilder<>(
                    builder,
                    id.name(),
                    state,
                    new Transition.Trigger<>(label, matches, false, Set.of(kind)),
                    group))
            .toList());
  }
}
