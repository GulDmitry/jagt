package dev.jagt.statechart;

import java.util.Set;
import java.util.stream.Stream;

public final class ClassSection<E, X, F> {

  private final StatechartBuilder<E, X, F> builder;
  private final ClassDecls classes;

  ClassSection(StatechartBuilder<E, X, F> builder, ClassDecls classes) {
    this.builder = builder;
    this.classes = classes;
  }

  /**
   * Every leaf of {@code root} is a kind of move the chart classifies: per region it is addressed
   * to ({@link #addressed}), each state either has an edge for it or is declared {@link #ignores}
   * or {@link #refuses}; {@link StatechartBuilder#build} fails on a state with none.
   */
  public StatechartBuilder<E, X, F> moves(Class<? extends E> root) {
    classes.moves(root);
    return builder;
  }

  /** {@code kind} is the concern of {@code regions}, and of no other region. */
  public StatechartBuilder<E, X, F> addressed(Class<? extends E> kind, RegionId<?>... regions) {
    classes.addressed(kind, Stream.of(regions).map(RegionId::name).toList());
    return builder;
  }

  /** {@code kind} is addressed to no region of this chart: the region of {@code role} adds it. */
  public StatechartBuilder<E, X, F> ownedByRole(Class<? extends E> kind, String role) {
    classes.ownedByRole(kind, role);
    return builder;
  }

  /**
   * {@code kind} is bookkeeping: it concerns no region and no role, takes no edge and is applied as
   * it stands.
   */
  public StatechartBuilder<E, X, F> bookkeeping(Class<? extends E> kind) {
    classes.bookkeeping(kind);
    return builder;
  }

  /** {@code kind} changes nothing in {@code states} of {@code id}, for {@code why}. */
  public <S extends Enum<S>> StatechartBuilder<E, X, F> ignores(
      RegionId<S> id, Class<? extends E> kind, Set<S> states, String why) {
    classes.declare(id.name(), kind, states, false, why);
    return builder;
  }

  /** {@code kind} is turned away in {@code states} of {@code id}, under the name {@code named}. */
  public <S extends Enum<S>> StatechartBuilder<E, X, F> refuses(
      RegionId<S> id, Class<? extends E> kind, Set<S> states, String named) {
    classes.declare(id.name(), kind, states, true, named);
    return builder;
  }
}
