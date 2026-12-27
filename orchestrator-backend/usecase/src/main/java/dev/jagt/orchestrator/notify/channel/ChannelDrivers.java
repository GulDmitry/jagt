package dev.jagt.orchestrator.notify.channel;

import dev.jagt.orchestrator.port.channel.ChannelDriver;
import java.util.List;

public record ChannelDrivers(List<ChannelDriver> all) {

  public ChannelDrivers {
    all = List.copyOf(all);
  }

  public List<ChannelDriver> ofKind(String kind) {
    return all.stream().filter(driver -> driver.kind().equals(kind)).toList();
  }

  public List<String> kinds() {
    return all.stream().map(ChannelDriver::kind).sorted().toList();
  }
}
