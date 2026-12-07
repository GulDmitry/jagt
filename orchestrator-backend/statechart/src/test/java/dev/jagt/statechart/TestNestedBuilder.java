package dev.jagt.statechart;

import dev.jagt.statechart.TestIrpBuilder.Ev;
import java.util.Set;

record TestNestedBuilder() {

  static final RegionId<Top> OUTER = new RegionId<>("outer", Top.class);

  static final RegionId<LaneA> LANE_A = new RegionId<>("laneA", LaneA.class);

  static final RegionId<LaneB> LANE_B = new RegionId<>("laneB", LaneB.class);

  static final RegionId<Cell> CELL_C = new RegionId<>("cellC", Cell.class);

  static final RegionId<Cell> CELL_D = new RegionId<>("cellD", Cell.class);

  static StatechartBuilder<Ev, String, String> skeleton() {
    return Statechart.<Ev, String, String>builder()
        .states()
        .region(OUTER, Top.START, Set.of(Top.DONE))
        .states()
        .region(LANE_A, LaneA.INNER, Set.of(LaneA.FINISHED))
        .states()
        .region(LANE_B, LaneB.WHOLE, Set.of(LaneB.FINISHED))
        .states()
        .region(CELL_C, Cell.WORKING, Set.of(Cell.FINISHED))
        .states()
        .region(CELL_D, Cell.WORKING, Set.of(Cell.FINISHED))
        .states()
        .parallel(OUTER, Top.P, LANE_A, LANE_B)
        .states()
        .parallel(LANE_A, LaneA.INNER, CELL_C, CELL_D)
        .transitions()
        .onMatching(OUTER, Top.START, "go", e -> "go".equals(e.name()))
        .to(Top.P)
        .transitions()
        .onMatching(OUTER, Top.P, "leave", e -> "leave".equals(e.name()))
        .to(Top.DONE)
        .transitions()
        .onMatching(LANE_A, LaneA.INNER, "out", e -> "out".equals(e.name()))
        .to(LaneA.FINISHED)
        .transitions()
        .onMatching(LANE_B, LaneB.WHOLE, "end", e -> "end".equals(e.name()))
        .to(LaneB.FINISHED)
        .transitions()
        .onMatching(CELL_C, Cell.WORKING, "finishC", e -> "finishC".equals(e.name()))
        .to(Cell.FINISHED)
        .transitions()
        .onMatching(CELL_D, Cell.WORKING, "finishD", e -> "finishD".equals(e.name()))
        .to(Cell.FINISHED);
  }

  enum Top {
    START,
    P,
    DONE
  }

  enum LaneA {
    INNER,
    FINISHED
  }

  enum LaneB {
    WHOLE,
    FINISHED
  }

  enum Cell {
    WORKING,
    FINISHED
  }
}
