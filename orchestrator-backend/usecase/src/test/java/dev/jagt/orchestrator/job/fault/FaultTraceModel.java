package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.testing.FakeClock;
import java.util.ArrayList;
import java.util.List;

final class FaultTraceModel {

  private final FakeClock clock;
  private final long startedAt;
  private final List<String> lines = new ArrayList<>();
  private final List<String> failures = new ArrayList<>();
  private final FaultTellingsModel tellings = new FaultTellingsModel();
  private final List<String> breaches = new ArrayList<>();

  FaultTraceModel(FakeClock clock) {
    this.clock = clock;
    startedAt = clock.millis();
  }

  long startedAt() {
    return startedAt;
  }

  String stamp(String what) {
    return "+" + (clock.millis() - startedAt) / 1_000 + "s " + what;
  }

  void add(String line) {
    lines.add(line);
  }

  FaultTellingsModel tellings() {
    return tellings;
  }

  void breach(String breach) {
    breaches.add(breach);
  }

  List<String> breaches() {
    return List.copyOf(breaches);
  }

  void fail(String failure) {
    failures.add(failure);
  }

  List<String> failures() {
    return List.copyOf(failures);
  }

  List<String> lines() {
    return List.copyOf(lines);
  }

  String told(String task, String schedule) {
    return task + " under " + schedule + ":\n  " + String.join("\n  ", lines);
  }
}
