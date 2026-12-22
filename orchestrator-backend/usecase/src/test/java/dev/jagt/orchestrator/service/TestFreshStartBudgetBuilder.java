package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestOwedStopsBuilder.owedStops;

import java.time.Clock;
import lombok.With;

@With
public record TestFreshStartBudgetBuilder() {

  public static TestFreshStartBudgetBuilder freshStartBudget() {
    return new TestFreshStartBudgetBuilder();
  }

  public FreshStartBudget build(ConfigService config, Clock clock, StateService state) {
    return new FreshStartBudget(config, clock, owedStops().build(state, clock), state);
  }
}
