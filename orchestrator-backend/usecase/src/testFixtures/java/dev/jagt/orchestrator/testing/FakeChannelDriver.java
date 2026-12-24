package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import java.util.ArrayList;
import java.util.List;

public class FakeChannelDriver implements ChannelDriver {

  public static final String KIND = "fake";
  public static final String REFUSED = "refused";

  private final List<ChannelMessage> delivered = new ArrayList<>();

  @Override
  public String kind() {
    return KIND;
  }

  @Override
  public void deliver(ChannelAddress address, ChannelMessage message) {
    if (REFUSED.equals(address.name())) {
      throw new PortFailure("the channel refused the post");
    }
    delivered.add(message);
  }

  public List<ChannelMessage> delivered() {
    return List.copyOf(delivered);
  }
}
