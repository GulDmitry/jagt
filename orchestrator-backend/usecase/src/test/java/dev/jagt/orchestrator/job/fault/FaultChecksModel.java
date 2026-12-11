package dev.jagt.orchestrator.job.fault;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

final class FaultChecksModel {

  private final Deque<String> pipelines = new ArrayDeque<>(List.of("running"));
  private boolean readable = true;
  private long breakerUntil;
  private Optional<FaultReadModel> late = Optional.empty();

  void run(String... reads) {
    readable = true;
    pipelines.clear();
    pipelines.addAll(List.of(reads));
  }

  void unreadable() {
    readable = false;
  }

  void breakerOpenUntil(long millis) {
    breakerUntil = millis;
  }

  boolean isReadable() {
    return readable;
  }

  boolean isBroken(long now) {
    return now < breakerUntil;
  }

  String nextPipeline() {
    return pipelines.size() > 1 ? pipelines.removeFirst() : pipelines.getFirst();
  }

  void holdLate(FaultReadModel read) {
    late = Optional.of(read);
  }

  Optional<FaultReadModel> takeLate() {
    Optional<FaultReadModel> held = late;
    late = Optional.empty();
    return held;
  }
}
