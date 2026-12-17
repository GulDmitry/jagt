package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

final class EdgeDraft<E, F, S extends Enum<S>> {

  private final String region;
  private final S source;
  private final Transition.Trigger<E> trigger;
  private final int group;
  private final Consumer<Transition<E, F>> sink;
  private final List<Function<Optional<E>, F>> effects = new ArrayList<>();
  private final List<E> raises = new ArrayList<>();
  private Transition.TransitionGuard<E> gate = (_, _) -> true;

  EdgeDraft(
      String region,
      S source,
      Transition.Trigger<E> trigger,
      int group,
      Consumer<Transition<E, F>> sink) {
    this.sink = sink;
    this.region = region;
    this.source = source;
    this.trigger = trigger;
    this.group = group;
  }

  void gate(Transition.TransitionGuard<E> guard) {
    gate = guard;
  }

  void effect(Function<Optional<E>, F> effect) {
    effects.add(effect);
  }

  void raise(E event) {
    raises.add(event);
  }

  void requireEvent(String method) {
    if (trigger.eventless()) {
      throw new IllegalStateException(method + " reads an event, an eventless transition has none");
    }
  }

  void finish(Transition.Goal goal, Transition.Type type) {
    sink.accept(
        new Transition<>(
            region,
            source,
            goal,
            type,
            trigger,
            gate,
            new Transition.Response<>(List.copyOf(effects), List.copyOf(raises)),
            group));
  }
}
