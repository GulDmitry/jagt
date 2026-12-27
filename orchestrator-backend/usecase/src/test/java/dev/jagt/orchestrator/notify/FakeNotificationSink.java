package dev.jagt.orchestrator.notify;

import dev.jagt.orchestrator.notify.channel.ChannelPosts;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.port.channel.NotificationSink;
import java.util.List;
import java.util.function.Function;

public final class FakeNotificationSink implements NotificationSink {

  private final Function<String, List<ChannelAddress>> routes;
  private final ChannelPosts posts;

  public FakeNotificationSink(Function<String, List<ChannelAddress>> routes, ChannelPosts posts) {
    this.routes = routes;
    this.posts = posts;
  }

  @Override
  public void send(Notification notification) {
    ChannelMessage message =
        new ChannelMessage(
            notification.point(),
            notification.taskId(),
            notification.alias(),
            notification.title(),
            notification.body(),
            Attempt.untracked());
    routes.apply(notification.point()).forEach(to -> posts.post(to, message));
  }
}
