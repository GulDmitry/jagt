package dev.jagt.orchestrator.notify;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.notify.channel.ChannelPosts;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.port.channel.NotificationSink;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import dev.jagt.orchestrator.testing.FakeReach;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import org.junit.jupiter.api.Test;

abstract class NotificationsContractTest {

  static final ChannelAddress DESKTOP = new ChannelAddress("desktop", "fake", "", List.of());
  static final ChannelAddress TEAM = new ChannelAddress("team", "fake", "", List.of());

  private final FakeChannelDriver driver = new FakeChannelDriver();
  private final ChannelPosts posts =
      new ChannelPosts(
          List.of(driver), new FakeReach(), Runnable::run, mock(ScheduledExecutorService.class));

  abstract NotificationSink sinkRouting(
      String point, List<ChannelAddress> channels, ChannelPosts posts);

  @Test
  void tellsEveryChannelRoutedForThePointItsTitleAndBody() {
    NotificationSink sink = sinkRouting(Point.DEPLOYED.id(), List.of(DESKTOP, TEAM), posts);

    sink.send(Notification.deployed(Point.DEPLOYED.id(), "ABC-42", "landed"));

    assertThat(driver.delivered())
        .containsExactly(
            new ChannelMessage(
                "deployed", "ABC-42", null, "deployed", "landed", Attempt.untracked()),
            new ChannelMessage(
                "deployed", "ABC-42", null, "deployed", "landed", Attempt.untracked()));
  }

  @Test
  void tellsNothingForPointNoChannelIsRoutedFor() {
    NotificationSink sink = sinkRouting(Point.DEPLOYED.id(), List.of(DESKTOP), posts);

    sink.send(Notification.housekeeping(Point.HOUSEKEEPING.id(), "2 orphans", "see the log"));

    assertThat(driver.delivered()).isEmpty();
  }

  @Test
  void tellsOnlyTheChannelsRoutedForThePointSent() {
    NotificationSink sink = sinkRouting(Point.DEPLOYED.id(), List.of(TEAM), posts);

    sink.send(Notification.deployed(Point.DEPLOYED.id(), "ABC-42", "landed"));
    sink.send(Notification.housekeeping(Point.HOUSEKEEPING.id(), "2 orphans", "see the log"));

    assertThat(driver.delivered()).extracting(ChannelMessage::point).containsExactly("deployed");
  }
}
