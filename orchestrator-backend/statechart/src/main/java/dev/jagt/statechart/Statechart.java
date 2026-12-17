package dev.jagt.statechart;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Regions run in parallel and a macrostep is pure. Within a microstep every region picks the
 * enabled transition of its innermost state, the first in document order among equals, against the
 * configuration from before it; exits, children first, come before transition effects and entries,
 * parents first, after them; then eventless transitions run, then raised events in raise order,
 * until none is enabled. Every region final raises the chart's own completion and halts it. A
 * transition to its own state still exits it; an internal one does not, and one to a descendant of
 * its compound source leaves the source entered. A parallel state is entered and exited with its
 * regions, which are active only while it is; a transition of the parallel state is dropped when a
 * region of it has one enabled. A datum is computed from the data model the caller passes only when
 * a guard first reads it, and once for the whole macrostep.
 */
public final class Statechart<E, X, F> {

  static final int DEFAULT_CEILING = 100;

  private final Workings<E, X, F> workings;
  private final ConfigurationReader<E, F> reader;
  private final List<Datum<X>> data;
  private final List<Transition<E, F>> transitions;
  private final Classes<E, F> classes;

  Statechart(
      List<Region<E, F>> regions,
      List<Datum<X>> data,
      List<Transition<E, F>> transitions,
      int ceiling,
      Optional<Function<Completed, E>> completion,
      Classes<E, F> classes) {
    Regions<E, F> indexed = new Regions<>(regions);
    workings =
        new Workings<>(
            indexed,
            new Edges<>(transitions),
            new Evaluation<>(indexed, data),
            ceiling,
            completion);
    this.reader = new ConfigurationReader<>(indexed);
    this.classes = classes;
    this.data = data;
    this.transitions = transitions;
  }

  public static <E, X, F> StatechartBuilder<E, X, F> builder() {
    return new StatechartBuilder<>();
  }

  public Configuration initial() {
    return workings.regions().initial();
  }

  public Configuration configuration(Map<String, String> plain) {
    return configuration(plain, Map.of());
  }

  public Configuration configuration(Map<String, String> plain, Map<String, String> history) {
    return reader.read(plain, history);
  }

  public Macrostep<F> step(Configuration start, X dataModel, E event) {
    return new Interpreter<>(workings, start, dataModel).run(event);
  }

  /**
   * Whether a transition leaving {@code region} takes {@code event} in {@code start}; nothing moves
   * and nothing is emitted.
   */
  public <S extends Enum<S>> boolean takes(
      RegionId<S> region, Configuration start, X dataModel, E event) {
    Map<String, Enum<?>> computed = new HashMap<>();
    Active active = workings.evaluation().active(start, dataModel, computed);
    Enum<?> state =
        start
            .find(region.name())
            .orElseThrow(() -> new IllegalArgumentException("no region " + region.name()));
    return workings.regions().list().stream()
        .filter(r -> r.name().equals(region.name()))
        .anyMatch(r -> workings.edges().select(r, state, active, Optional.of(event)).isPresent());
  }

  /**
   * The places {@code event}'s kind has no class in {@code start}, each as {@code region.state}, or
   * the kind itself where it is no kind of move; empty where the chart declares no kinds.
   */
  public List<String> unclassified(Configuration start, E event) {
    return classes.unclassified(start, event);
  }

  public String render() {
    return Mermaid.render(workings.regions().list(), data, transitions);
  }
}
