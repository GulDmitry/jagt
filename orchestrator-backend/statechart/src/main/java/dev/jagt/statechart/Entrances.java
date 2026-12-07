package dev.jagt.statechart;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

final class Entrances<E, F> {

  private final Regions<E, F> regions;
  private final Optional<Function<Completed, E>> completion;
  private final MacrostepRun<E, F> run;

  Entrances(
      Regions<E, F> regions, Optional<Function<Completed, E>> completion, MacrostepRun<E, F> run) {
    this.regions = regions;
    this.completion = completion;
    this.run = run;
  }

  void enter(Taken<E, F> taken) {
    Traversal move = taken.entering(run.config());
    run.moveTo(run.config().with(taken.region().name(), move.leaf()));
    enterAll(taken.region(), move.entries());
  }

  void raiseCompletions(Set<Completed> doneBefore, boolean wasComplete) {
    completion.ifPresent(factory -> {
      regions.doneParallels(run.config()).stream()
          .filter(done -> !doneBefore.contains(done))
          .forEach(done -> run.raise(factory.apply(done)));
      if (!wasComplete && regions.complete(run.config())) {
        run.raise(factory.apply(new Completed.WholeChart()));
      }
    });
  }

  private void enterAll(Region<E, F> region, List<Traversal.Entry> entries) {
    for (Traversal.Entry entry : entries) {
      run.emit(region.entryEffects(entry));
      run.raiseAll(region.raisesOnEntry(entry.state()));
      completed(region, entry.state()).ifPresent(run::raise);
      for (String name : region.tree().regionsOf(entry.state())) {
        Region<E, F> sub = regions.byName(name);
        run.moveTo(run.config().with(name, sub.startLeaf()));
        enterAll(sub, sub.startEntries());
      }
    }
  }

  private Optional<E> completed(Region<E, F> region, Enum<?> entered) {
    return completion
        .filter(_ -> region.finals().contains(entered))
        .flatMap(factory ->
            region
                .tree()
                .parent(entered)
                .map(parent -> factory.apply(new Completed.OfState(region.name(), parent.name()))));
  }
}
