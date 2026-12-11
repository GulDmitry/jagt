package dev.jagt.orchestrator.job.checker.wiring;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.testing.FakeClock;

public record TestCheckerLedgersBuilder() {

  public static TestCheckerLedgersBuilder checkerLedgers() {
    return new TestCheckerLedgersBuilder();
  }

  public CheckerLedgers build(OrchestratorPaths paths, TicketTexts tickets) {
    return new CheckerLedgers(
        paths.markerPaths(), paths.olderPlacements(), new FakeClock(), tickets);
  }
}
