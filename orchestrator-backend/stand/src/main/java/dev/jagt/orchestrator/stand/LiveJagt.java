package dev.jagt.orchestrator.stand;

import java.nio.file.Path;

final class LiveJagt {

  private final Path root;
  private JagtEngine engine;
  private StandMarker marker;

  LiveJagt(Path root, JagtEngine engine, StandMarker marker) {
    this.root = root;
    this.engine = engine;
    this.marker = marker;
  }

  JagtEngine engine() {
    return engine;
  }

  StandMarker marker() {
    return marker;
  }

  void restart() {
    restart(Restart.JVM);
  }

  void restart(Restart how) {
    engine = engine.restart(how);
    marker = marker.withJagt(engine.inspection().pid(), engine.port()).writeTo(root);
  }

  String windows() {
    return engine.inspection().windows();
  }

  void passed() {
    marker = marker.withOutcome(StandMarker.PASSED);
  }
}
