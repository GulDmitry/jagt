package dev.jagt.orchestrator.job.reconcile.exhausted;

import dev.jagt.orchestrator.service.StateService;

public record TestExhaustedRowsBuilder(StateService state) {

  public static TestExhaustedRowsBuilder exhaustedRows(StateService state) {
    return new TestExhaustedRowsBuilder(state);
  }

  public ExhaustedRows build() {
    return new ExhaustedRows(state);
  }
}
