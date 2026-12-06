package dev.jagt.statechart;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;

final class MacrostepRun<E, F> {

  private Configuration config;
  private final List<F> effects = new ArrayList<>();
  private final List<Fired> fired = new ArrayList<>();
  private final Deque<E> queue = new ArrayDeque<>();
  private int followUps;

  MacrostepRun(Configuration start) {
    config = start;
  }

  Configuration config() {
    return config;
  }

  void moveTo(Configuration next) {
    config = next;
  }

  int countFollowUp() {
    return ++followUps;
  }

  void emit(Collection<? extends F> more) {
    effects.addAll(more);
  }

  List<F> effects() {
    return List.copyOf(effects);
  }

  void fire(Fired transition) {
    fired.add(transition);
  }

  List<Fired> fired() {
    return List.copyOf(fired);
  }

  void raise(E event) {
    queue.add(event);
  }

  void raiseAll(Collection<? extends E> events) {
    queue.addAll(events);
  }

  boolean raisedNone() {
    return queue.isEmpty();
  }

  E nextRaised() {
    return queue.remove();
  }
}
