package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

final class FaultChannelModel extends FakeChannelDriver {

  private @Nullable FaultSceneModel scene;

  void answerFor(FaultSceneModel answering) {
    scene = answering;
  }

  @Override
  public Delivery deliver(ChannelAddress address, ChannelMessage message) {
    FaultSceneModel answering = Objects.requireNonNull(scene, "channel not answered");
    FaultTraceModel trace = answering.trace();
    if (answering.outside().takePostFailure()) {
      trace.add(trace.stamp("channel") + " refused " + message.point());
      throw new PortFailure("the channel answered 500");
    }
    Delivery answer = super.deliver(address, message);
    trace.tellings().tell(message.point() + " posted for " + message.text());
    trace.add(trace.stamp("channel") + " posted " + message.point());
    return answer;
  }
}
