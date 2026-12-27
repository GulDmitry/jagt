package dev.jagt.orchestrator.notify;

import dev.jagt.orchestrator.notify.channel.ChannelPosts;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.NotificationSink;
import java.util.List;

class NotificationsFakeContractTest extends NotificationsContractTest {

  @Override
  NotificationSink sinkRouting(String point, List<ChannelAddress> channels, ChannelPosts posts) {
    return new FakeNotificationSink(sent -> sent.equals(point) ? channels : List.of(), posts);
  }
}
