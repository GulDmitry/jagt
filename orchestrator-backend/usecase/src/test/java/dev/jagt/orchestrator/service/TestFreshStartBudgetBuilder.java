package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestOwedStopsBuilder.owedStops;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.testing.FakeHost;
import java.time.Clock;
import lombok.With;

@With
public record TestFreshStartBudgetBuilder(HostMachine host) {

  public static TestFreshStartBudgetBuilder freshStartBudget() {
    return new TestFreshStartBudgetBuilder(FakeHost.machine());
  }

  public FreshStartBudget build(ConfigService config, Clock clock, StateService state) {
    return new FreshStartBudget(
        config,
        clock,
        owedStops().build(state, clock),
        state,
        new StartGate(_ -> null, config, host, clock));
  }
}
