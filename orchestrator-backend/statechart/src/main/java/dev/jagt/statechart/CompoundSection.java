package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class CompoundSection<E, X, F> {

  private final StatechartBuilder<E, X, F> builder;
  private final Function<String, RegionDecls<E, F>> decls;

  CompoundSection(StatechartBuilder<E, X, F> builder, Function<String, RegionDecls<E, F>> decls) {
    this.builder = builder;
    this.decls = decls;
  }

  /** The transition content of a compound state's initial pseudostate. */
  public <S extends Enum<S>> StatechartBuilder<E, X, F> onInitial(
      RegionId<S> id, S compound, F effect) {
    decls.apply(id.name()).initialEffect(compound, effect);
    return builder;
  }

  /** A compound state entered by default enters {@code initial}, one of its children. */
  // javac -Xlint:varargs refuses handing the varargs array on, so it is copied by a loop
  @SuppressWarnings("PMD.UseArraysAsList")
  @SafeVarargs
  public final <S extends Enum<S>> StatechartBuilder<E, X, F> compound(
      RegionId<S> id, S parent, S initial, S... children) {
    List<Enum<?>> kids = new ArrayList<>();
    for (S child : children) {
      kids.add(child);
    }
    decls.apply(id.name()).compound(parent, initial, kids);
    return builder;
  }

  /** A compound state entered by default enters its first child in document order. */
  public <S extends Enum<S>> StatechartBuilder<E, X, F> compound(
      RegionId<S> id, S parent, Set<S> children) {
    decls
        .apply(id.name())
        .compoundByDefault(parent, children.stream().sorted().<Enum<?>>map(c -> c).toList());
    return builder;
  }

  /**
   * A history pseudostate of {@code compound}: entering it through {@code toHistory} resumes what
   * was active when the compound was last exited, or {@code target}, a state inside it, when it
   * never was.
   */
  public <S extends Enum<S>> StatechartBuilder<E, X, F> history(
      RegionId<S> id, S compound, History kind, S target) {
    decls.apply(id.name()).history(compound, kind, target);
    return builder;
  }
}
