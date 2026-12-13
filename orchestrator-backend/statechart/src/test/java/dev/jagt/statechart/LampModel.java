package dev.jagt.statechart;

final class LampModel {

  static final RegionId<Power> POWER = new RegionId<>("power", Power.class);
  static final RegionId<Mode> MODE = new RegionId<>("mode", Mode.class);
  static final RegionId<Stage> STAGE = new RegionId<>("stage", Stage.class);
  static final RegionId<Gear> GEAR = new RegionId<>("gear", Gear.class);
  static final DataId<Mode> LEVEL = new DataId<>("level", Mode.class);
  static final DataId<Mode> GLOW = new DataId<>("glow", Mode.class);
  static final RegionId<Mode> LEVEL_REGION = new RegionId<>("level", Mode.class);
  static final RegionId<Mode> GLOW_REGION = new RegionId<>("glow", Mode.class);

  private LampModel() {}

  enum Power {
    OFF,
    ON
  }

  enum Mode {
    DIM,
    BRIGHT
  }

  enum Stage {
    LOW,
    MID,
    HIGH
  }

  enum Gear {
    P,
    R,
    N,
    D
  }

  record Readings(Mode level) {}

  interface Event {}

  record Press() implements Event {}

  record Tick() implements Event {}

  record Hit() implements Event {}
}
