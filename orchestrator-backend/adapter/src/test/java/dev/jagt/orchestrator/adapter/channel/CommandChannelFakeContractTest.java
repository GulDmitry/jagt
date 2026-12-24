package dev.jagt.orchestrator.adapter.channel;

import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import java.util.List;

class CommandChannelFakeContractTest extends CommandChannelContractTest {

  private final ChannelDriver driver = new FakeChannelDriver();

  @Override
  ChannelDriver driver() {
    return driver;
  }

  @Override
  ChannelAddress landing() {
    return new ChannelAddress("ops", FakeChannelDriver.KIND, "", List.of());
  }

  @Override
  ChannelAddress refusing() {
    return new ChannelAddress(FakeChannelDriver.REFUSED, FakeChannelDriver.KIND, "", List.of());
  }
}
