package dev.jagt.orchestrator.adapter.linux;

import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.testing.FakeTerminalDriver;

class LinuxKittyTerminalDriverFakeContractTest extends LinuxKittyTerminalDriverContractTest {

  private final FakeTerminalDriver terminal = new FakeTerminalDriver();

  @Override
  TerminalDriver terminal() {
    return terminal;
  }

  @Override
  int viewersOpened() {
    return terminal.viewersOpened();
  }
}
