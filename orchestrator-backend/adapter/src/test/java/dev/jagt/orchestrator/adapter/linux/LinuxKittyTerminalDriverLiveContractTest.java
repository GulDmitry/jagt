package dev.jagt.orchestrator.adapter.linux;

import dev.jagt.orchestrator.adapter.terminal.KittyProperties;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;

class LinuxKittyTerminalDriverLiveContractTest extends LinuxKittyTerminalDriverContractTest {

  private final KittyInstancesModel kitty = new KittyInstancesModel();
  private final TerminalDriver terminal =
      new LinuxKittyTerminalDriver(
          kitty, new KittyProperties("kitty", ""), new FakeClock(), FakeHost.machine());

  @Override
  TerminalDriver terminal() {
    return terminal;
  }

  @Override
  int viewersOpened() {
    return kitty.viewersOpened();
  }
}
