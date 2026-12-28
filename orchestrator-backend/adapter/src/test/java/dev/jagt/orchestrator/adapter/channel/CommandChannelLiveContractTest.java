package dev.jagt.orchestrator.adapter.channel;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import java.util.List;

class CommandChannelLiveContractTest extends CommandChannelContractTest {

  private final ChannelDriver driver = new CommandChannel(new ProcessRunner(new ChildProcesses()));

  @Override
  ChannelDriver driver() {
    return driver;
  }

  @Override
  ChannelAddress landing() {
    return new ChannelAddress("ops", "command", "", List.of("sh", "-c", "cat > /dev/null"));
  }

  @Override
  ChannelAddress refusing() {
    return new ChannelAddress("ops", "command", "", List.of("sh", "-c", "exit 3"));
  }
}
