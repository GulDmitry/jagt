package dev.jagt.orchestrator.stand.invariant;

import java.util.List;

@FunctionalInterface
public interface Invariant {

  List<Violation> check(RunRecord run);
}
