package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.service.StateService;

public record TestSilenceAlertBuilder() {

  public static TestSilenceAlertBuilder silenceAlert() {
    return new TestSilenceAlertBuilder();
  }

  public SilenceAlert build(StateService state) {
    return new SilenceAlert(state);
  }
}
