package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.reach.ScenarioReach;

public final class FakeScenarioReach implements ScenarioReach {

  private final boolean ready;

  private FakeScenarioReach(boolean ready) {
    this.ready = ready;
  }

  public static FakeScenarioReach open() {
    return new FakeScenarioReach(true);
  }

  public static FakeScenarioReach closed() {
    return new FakeScenarioReach(false);
  }

  @Override
  public boolean ready() {
    return ready;
  }
}
