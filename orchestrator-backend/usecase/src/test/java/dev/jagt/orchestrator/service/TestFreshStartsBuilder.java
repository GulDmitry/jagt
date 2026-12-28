package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestFreshStartBudgetBuilder.freshStartBudget;
import static dev.jagt.orchestrator.service.TestHumanInWindowBuilder.humanInWindow;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.relay.InstructionWriter;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.testing.FakeHost;
import java.time.Clock;
import lombok.With;

@With
public record TestFreshStartsBuilder(HostMachine host) {

  public static TestFreshStartsBuilder freshStarts() {
    return new TestFreshStartsBuilder(FakeHost.machine());
  }

  public FreshStarts build(
      AgentWindows windows,
      DraftReads drafts,
      StateService state,
      SessionRoles roles,
      InstructionWriter writer,
      ConfigService config,
      Clock clock) {
    return new FreshStarts(
        windows,
        humanInWindow().build(windows, drafts, state, roles),
        state,
        writer,
        freshStartBudget().withHost(host).build(config, clock, state));
  }
}
