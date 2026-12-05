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
        .region(OUTER, initial, Set.of(Outer.DONE))
        .region(LEFT, leftInitial, Set.of(Branch.FINISHED))
        .region(RIGHT, Branch.WHOLE, Set.of(Branch.FINISHED))
        .compound(OUTER, Outer.WRAP, Outer.P, Outer.P)
        .compound(LEFT, Branch.WHOLE, Branch.WORKING, Branch.WORKING, Branch.FINISHED)
        .compound(RIGHT, Branch.WHOLE, Branch.WORKING, Branch.WORKING, Branch.FINISHED)
        .parallel(OUTER, Outer.P, LEFT, RIGHT)
        .onMatching(OUTER, Outer.START, "go", e -> "go".equals(e.name()))
        .to(Outer.WRAP)
        .onMatching(OUTER, Outer.P, "leave", e -> "leave".equals(e.name()))
        .to(Outer.DONE)
        .onMatching(OUTER, Outer.DONE, "restart", e -> "restart".equals(e.name()))
        .to(Outer.START)
        .onMatching(LEFT, Branch.WORKING, "finishLeft", e -> "finishLeft".equals(e.name()))
        .to(Branch.FINISHED)
        .onMatching(LEFT, Branch.FINISHED, "again", e -> "again".equals(e.name()))
        .to(Branch.WORKING)
        .onMatching(RIGHT, Branch.WORKING, "finishRight", e -> "finishRight".equals(e.name()))
        .to(Branch.FINISHED)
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
