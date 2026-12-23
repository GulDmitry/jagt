package dev.jagt.statechart;

import java.util.Set;

record TestDoorBuilder() {

  static final RegionId<Door> DOOR = new RegionId<>("door", Door.class);
  static final RegionId<Hall> HALL = new RegionId<>("hall", Hall.class);
  static final RegionId<Bell> BELL = new RegionId<>("bell", Bell.class);

  static StatechartBuilder<Nudge, String, String> shovedBothWays() {
    StatechartBuilder<Nudge, String, String> builder =
        Statechart.<Nudge, String, String>builder()
            .states()
            .region(DOOR, Door.SHUT)
            .classes()
            .moves(Nudge.class)
            .classes()
            .addressed(Nudge.Shove.class, DOOR)
            .classes()
            .addressed(Nudge.Tug.class, DOOR);
    builder
        .transitions()
        .onMatching(DOOR, Door.SHUT, Nudge.Shove.class, "shove", _ -> true)
        .to(Door.OPEN);
    builder
        .transitions()
        .onMatching(DOOR, Door.OPEN, Nudge.Shove.class, "shove", _ -> true)
        .to(Door.SHUT);
    return builder;
  }

  static StatechartBuilder<Nudge, String, String> shoveAddressed() {
    return Statechart.<Nudge, String, String>builder()
        .states()
        .region(DOOR, Door.SHUT)
        .classes()
        .moves(Nudge.class)
        .classes()
        .addressed(Nudge.Shove.class, DOOR);
  }

  static StatechartBuilder<Nudge, String, String> shovedOnly() {
    StatechartBuilder<Nudge, String, String> builder = shoveAddressed();
    builder
        .transitions()
        .onMatching(DOOR, Door.OPEN, Nudge.Shove.class, "shove", _ -> true)
        .to(Door.SHUT);
    builder
        .transitions()
        .onMatching(DOOR, Door.SHUT, Nudge.Shove.class, "shove", _ -> true)
        .to(Door.OPEN);
    return builder;
  }

  static StatechartBuilder<Nudge, String, String> tuggedOnlyWhenShut() {
    StatechartBuilder<Nudge, String, String> builder = shovedBothWays();
    builder
        .transitions()
        .onMatching(DOOR, Door.SHUT, Nudge.Tug.class, "tug", _ -> true)
        .to(Door.OPEN);
    builder
        .classes()
        .ignores(DOOR, Nudge.Tug.class, Set.of(Door.OPEN), "an open door has nothing to pull");
    return builder;
  }

  enum Door {
    SHUT,
    OPEN
  }

  enum Bell {
    QUIET,
    RINGING
  }

  enum Hall {
    LOBBY,
    STAIRS,
    FIRST,
    SECOND
  }

  sealed interface Nudge {

    record Shove() implements Nudge {}

    record Tug() implements Nudge {}
  }
}
