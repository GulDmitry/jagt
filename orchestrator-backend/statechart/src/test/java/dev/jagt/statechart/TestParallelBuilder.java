package dev.jagt.statechart;

import dev.jagt.statechart.TestIrpBuilder.Ev;
import java.util.Set;

record TestParallelBuilder() {

  static final RegionId<Outer> OUTER = new RegionId<>("outer", Outer.class);

  static final RegionId<Branch> LEFT = new RegionId<>("left", Branch.class);

  static final RegionId<Branch> RIGHT = new RegionId<>("right", Branch.class);

  static StatechartBuilder<Ev, String, String> skeleton() {
    return skeleton(Outer.START, Branch.WHOLE);
  }

  static StatechartBuilder<Ev, String, String> skeleton(Outer initial, Branch leftInitial) {
    return Statechart.<Ev, String, String>builder()
        .states()
        .region(OUTER, initial, Set.of(Outer.DONE))
        .states()
        .region(LEFT, leftInitial, Set.of(Branch.FINISHED))
        .states()
        .region(RIGHT, Branch.WHOLE, Set.of(Branch.FINISHED))
        .compounds()
        .compound(OUTER, Outer.WRAP, Outer.P, Outer.P)
        .compounds()
        .compound(LEFT, Branch.WHOLE, Branch.WORKING, Branch.WORKING, Branch.FINISHED)
        .compounds()
        .compound(RIGHT, Branch.WHOLE, Branch.WORKING, Branch.WORKING, Branch.FINISHED)
        .states()
        .parallel(OUTER, Outer.P, LEFT, RIGHT)
        .transitions()
        .onMatching(OUTER, Outer.START, "go", e -> "go".equals(e.name()))
        .to(Outer.WRAP)
        .transitions()
        .onMatching(OUTER, Outer.P, "leave", e -> "leave".equals(e.name()))
        .to(Outer.DONE)
        .transitions()
        .onMatching(OUTER, Outer.DONE, "restart", e -> "restart".equals(e.name()))
        .to(Outer.START)
        .transitions()
        .onMatching(LEFT, Branch.WORKING, "finishLeft", e -> "finishLeft".equals(e.name()))
        .to(Branch.FINISHED)
        .transitions()
        .onMatching(LEFT, Branch.FINISHED, "again", e -> "again".equals(e.name()))
        .to(Branch.WORKING)
        .transitions()
        .onMatching(RIGHT, Branch.WORKING, "finishRight", e -> "finishRight".equals(e.name()))
        .to(Branch.FINISHED)
        .transitions()
        .onMatching(RIGHT, Branch.FINISHED, "again", e -> "again".equals(e.name()))
        .to(Branch.WORKING);
  }

  enum Outer {
    START,
    WRAP,
    P,
    DONE
  }

  enum Branch {
    WHOLE,
    WORKING,
    FINISHED
  }
}
