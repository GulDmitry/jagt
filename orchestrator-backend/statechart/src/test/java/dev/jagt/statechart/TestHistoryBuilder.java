package dev.jagt.statechart;

import dev.jagt.statechart.TestIrpBuilder.Ev;
import java.util.Set;

record TestHistoryBuilder() {

  static final RegionId<Place> PLACE = new RegionId<>("place", Place.class);

  static StatechartBuilder<Ev, String, String> skeleton() {
    return Statechart.<Ev, String, String>builder()
        .compounds()
        .compound(PLACE, Place.S0, Place.S01, Place.S01, Place.S02)
        .compounds()
        .compound(PLACE, Place.S01, Place.S011, Place.S011, Place.S012)
        .compounds()
        .compound(PLACE, Place.S02, Place.S021, Place.S021, Place.S022)
        .actions()
        .raiseOnEntry(PLACE, Place.S011, new Ev("enteringS011"))
        .actions()
        .raiseOnEntry(PLACE, Place.S012, new Ev("enteringS012"))
        .actions()
        .raiseOnEntry(PLACE, Place.S021, new Ev("enteringS021"))
        .actions()
        .raiseOnEntry(PLACE, Place.S022, new Ev("enteringS022"));
  }

  static Statechart<Ev, String, String> deepThenShallow() {
    return skeleton()
        .states()
        .region(PLACE, Place.S012, Set.of(Place.PASS))
        .compounds()
        .history(PLACE, Place.S0, History.SHALLOW, Place.S02)
        .compounds()
        .history(PLACE, Place.S0, History.DEEP, Place.S022)
        .actions()
        .onEntry(PLACE, Place.S0, "S0")
        .actions()
        .onEntry(PLACE, Place.S01, "S01")
        .actions()
        .onEntry(PLACE, Place.S011, "S011")
        .actions()
        .onEntry(PLACE, Place.S012, "S012")
        .transitions()
        .onMatching(PLACE, Place.S0, "first", e -> "first".equals(e.name()))
        .to(Place.S4)
        .transitions()
        .always(PLACE, Place.S4)
        .toHistory(Place.S0, History.DEEP)
        .transitions()
        .onMatching(PLACE, Place.S0, "enteringS012", e -> "enteringS012".equals(e.name()))
        .to(Place.S3)
        .transitions()
        .always(PLACE, Place.S3)
        .toHistory(Place.S0, History.SHALLOW)
        .transitions()
        .onMatching(PLACE, Place.S0, "enteringS011", e -> "enteringS011".equals(e.name()))
        .to(Place.PASS)
        .build();
  }

  enum Place {
    S0,
    S01,
    S011,
    S012,
    S02,
    S021,
    S022,
    S3,
    S4,
    PASS
  }

  enum Twin {
    S0,
    S01,
    S011,
    S02,
    S021,
    S022,
    S1,
    S11,
    S111,
    S12,
    S121,
    S122,
    S3,
    S4,
    PASS
  }
}
