package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

public class FakeChannelDriver implements ChannelDriver {

  public static final String KIND = "fake";
  public static final String REFUSED = "refused";

  private final List<ChannelMessage> delivered = new ArrayList<>();
  private final Queue<Delivery> answers = new ArrayDeque<>();
  private final String kind;

  public FakeChannelDriver() {
    this(KIND);
  }

  public FakeChannelDriver(String kind) {
    this.kind = kind;
  }

  public FakeChannelDriver answering(Delivery... next) {
    answers.addAll(List.of(next));
    return this;
  }

  @Override
  public String kind() {
    return kind;
  }

  @Override
  public Delivery deliver(ChannelAddress address, ChannelMessage message) {
    if (REFUSED.equals(address.name())) {
      return new Delivery.Failed(true, "the channel refused the post");
    }
    delivered.add(message);
    Delivery answer = answers.poll();
    return answer == null ? new Delivery.Delivered() : answer;
  }

  public List<ChannelMessage> delivered() {
    return List.copyOf(delivered);
  }
}
