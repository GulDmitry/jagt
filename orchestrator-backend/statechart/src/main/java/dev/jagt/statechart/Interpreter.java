package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * One macrostep: the event's microstep, then eventless transitions and internal events until
 * stable.
 */
final class Interpreter<E, X, F> {

  private final Workings<E, X, F> workings;
  private final X dataModel;
  private final Map<String, Enum<?>> computed = new HashMap<>();
  private final MacrostepRun<E, F> run;
  private final Exits<E, F> exits;
  private final Entrances<E, F> entrances;

  Interpreter(Workings<E, X, F> workings, Configuration start, X dataModel) {
    this.workings = workings;
    this.dataModel = dataModel;
    this.run = new MacrostepRun<>(start);
    exits = new Exits<>(workings.regions(), run);
    entrances = new Entrances<>(workings.regions(), workings.completion(), run);
  }

  Macrostep<F> run(E external) {
    Optional<E> given = Optional.of(external);
    List<Taken<E, F>> first = enabled(given);
    if (!first.isEmpty()) {
      microstep(new Selected<>(first, given));
    }
    int followUps = 0;
    Optional<Selected<E, F>> next = next();
    while (next.isPresent()) {
      microstep(next.get());
      followUps++;
      if (followUps > workings.ceiling()) {
        throw new RaiseCeilingExceeded(workings.ceiling(), run.fired());
      }
      next = next();
    }
    return new Macrostep<>(
        run.config(), run.effects(), workings.regions().complete(run.config()), run.fired());
  }

  private Optional<Selected<E, F>> next() {
    List<Taken<E, F>> taken = enabled(Optional.empty());
    Optional<E> event = Optional.empty();
    while (taken.isEmpty() && !run.raisedNone()) {
      event = Optional.of(run.nextRaised());
      taken = enabled(event);
    }
    return taken.isEmpty() ? Optional.empty() : Optional.of(new Selected<>(taken, event));
  }

  private List<Taken<E, F>> enabled(Optional<E> event) {
    List<Taken<E, F>> taken = new ArrayList<>();
    Active active = workings.evaluation().active(run.config(), dataModel, computed);
    for (Region<E, F> region : workings.regions().list()) {
      run.config()
          .find(region.name())
          .ifPresent(leaf ->
              workings
                  .edges()
                  .select(region, leaf, active, event)
                  .map(t -> Taken.of(region, t, leaf))
                  .ifPresent(taken::add));
    }
    return withoutPreempted(taken);
  }

  private List<Taken<E, F>> withoutPreempted(List<Taken<E, F>> taken) {
    Set<String> acting = new HashSet<>();
    taken.forEach(t -> acting.add(t.region().name()));
    return taken.stream()
        .filter(t ->
            t.move().exits().stream()
                .flatMap(state -> workings.regions().regionsUnder(t.region(), state).stream())
                .noneMatch(acting::contains))
        .toList();
  }

  private Active afterExits(List<Exits.Exited<E, F>> exited) {
    Map<String, Set<Enum<?>>> gone = new HashMap<>();
    exited.forEach(
        x -> gone.computeIfAbsent(x.region().name(), _ -> new HashSet<>()).add(x.state()));
    return workings.evaluation().active(run.config(), dataModel, computed, gone);
  }

  private void microstep(Selected<E, F> selected) {
    List<Exits.Exited<E, F>> exited = exits.of(selected.taken());
    exited.forEach(x -> run.emit(x.region().exitEffects(x.state())));
    for (Taken<E, F> t : selected.taken()) {
      run.emit(t.transition().effectsFor(selected.event()));
      run.raiseAll(t.transition().response().raises());
    }
    Active active = afterExits(exited);
    List<Taken<E, F>> resolved = selected.taken().stream().map(t -> t.resolved(active)).toList();
    resolved.forEach(t -> run.fire(t.transition().fired()));
    Set<Completed> doneBefore = workings.regions().doneParallels(run.config());
    boolean wasComplete = workings.regions().complete(run.config());
    exits.leave(exited, selected.taken());
    resolved.forEach(entrances::enter);
    entrances.raiseCompletions(doneBefore, wasComplete);
  }

  private record Selected<E, F>(List<Taken<E, F>> taken, Optional<E> event) {}
}
