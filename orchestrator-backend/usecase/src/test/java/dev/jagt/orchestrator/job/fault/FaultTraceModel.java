package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.testing.FakeClock;
import java.util.ArrayList;
import java.util.List;

final class FaultTraceModel {

  private final FakeClock clock;
  private final long startedAt;
  private final List<String> lines = new ArrayList<>();
  private final List<String> failures = new ArrayList<>();
  private final List<String> tellings = new ArrayList<>();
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

  void tell(String telling) {
    tellings.add(telling);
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

  List<String> toldTwice() {
    return tellings.stream()
        .filter(once -> tellings.indexOf(once) != tellings.lastIndexOf(once))
        .distinct()
        .toList();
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
