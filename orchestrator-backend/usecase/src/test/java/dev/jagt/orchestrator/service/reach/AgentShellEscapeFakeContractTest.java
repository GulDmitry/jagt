package dev.jagt.orchestrator.service.reach;

import dev.jagt.orchestrator.port.reach.ShellEscapeReach;
import dev.jagt.orchestrator.testing.FakeShellEscapeReach;

class AgentShellEscapeFakeContractTest extends AgentShellEscapeContractTest {

  @Override
  ShellEscapeReach cliWithShellEscape() {
    return FakeShellEscapeReach.open();
  }

  @Override
  ShellEscapeReach cliWithoutShellEscape() {
    return FakeShellEscapeReach.closed();
  }
}
