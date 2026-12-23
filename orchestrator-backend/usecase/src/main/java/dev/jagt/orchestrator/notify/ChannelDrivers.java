package dev.jagt.orchestrator.notify;

import dev.jagt.orchestrator.port.channel.ChannelDriver;
import java.util.List;

record ChannelDrivers(List<ChannelDriver> all) {

  ChannelDrivers {
    all = List.copyOf(all);
  }

  List<ChannelDriver> ofKind(String kind) {
    return all.stream().filter(driver -> driver.kind().equals(kind)).toList();
  }

  List<String> kinds() {
    return all.stream().map(ChannelDriver::kind).sorted().toList();
  }
}
