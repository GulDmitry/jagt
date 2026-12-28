package dev.jagt.orchestrator.notify.channel;

import static dev.jagt.orchestrator.notify.channel.ChannelPostsWorldModel.DEPLOYED;
import static dev.jagt.orchestrator.notify.channel.ChannelPostsWorldModel.TEAM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ChannelPostsTest {

  private final ChannelPostsWorldModel world = ChannelPostsWorldModel.of();
  private final ChannelDriver driver = world.driver();
  private final Reach reach = world.reach();
  private final ScheduledExecutorService retries = world.retries();
  private final ChannelPosts posts = world.posts();

  @Nested
  class PostingAndRetry {
    @Test
    void postsTheMessageWhereTheAddressPointsAndClearsTheMark() {
      posts.post(TEAM, DEPLOYED);

      verify(driver).deliver(TEAM, DEPLOYED);
      verify(reach).reached("notification", "team/deployed");
    }

    @Test
    void triesAgainAfterTenSecondsThenTwentyThenEveryThirty() {
      ArgumentCaptor<Runnable> retry = ArgumentCaptor.forClass(Runnable.class);
      doThrow(new PortFailure("HTTP 500")).when(driver).deliver(any(), any());

      posts.post(TEAM, DEPLOYED);
      verify(retries).schedule(retry.capture(), eq(10L), eq(TimeUnit.SECONDS));
      retry.getValue().run();
      verify(retries).schedule(retry.capture(), eq(20L), eq(TimeUnit.SECONDS));
      retry.getValue().run();
      verify(retries).schedule(retry.capture(), eq(30L), eq(TimeUnit.SECONDS));
      retry.getValue().run();

      verify(retries, times(2)).schedule(any(Runnable.class), eq(30L), eq(TimeUnit.SECONDS));
    }

    @Test
    void triesAgainAfterTenSecondsWhenTheChannelAnswersFailed() {
      when(driver.deliver(any(), any())).thenReturn(new Delivery.Failed(true, "busy"));

      posts.post(TEAM, DEPLOYED);

      verify(retries).schedule(any(Runnable.class), eq(10L), eq(TimeUnit.SECONDS));
      verify(reach, never()).reached(any(), any());
    }

    @Test
    void postsPendingPointsOfTwoTasksApart() {
      doThrow(new PortFailure("HTTP 500")).when(driver).deliver(any(), any());

      posts.post(TEAM, DEPLOYED);
      posts.post(
          TEAM,
          new ChannelMessage("deployed", "ABC-43", "p4", "", "p4 is live", Attempt.untracked()));

      verify(retries, times(2)).schedule(any(Runnable.class), anyLong(), any());
    }

    @Test
    void stopsTryingAndClearsTheMarkOnTheFirstRetryThatLands() {
      ArgumentCaptor<Runnable> retry = ArgumentCaptor.forClass(Runnable.class);
      doThrow(new PortFailure("HTTP 500"))
          .doReturn(new Delivery.Delivered())
          .when(driver)
          .deliver(any(), any());

      posts.post(TEAM, DEPLOYED);
      verify(retries).schedule(retry.capture(), eq(10L), eq(TimeUnit.SECONDS));
      retry.getValue().run();

      verify(reach).reached("notification", "team/deployed");
      verify(retries, times(1)).schedule(any(Runnable.class), anyLong(), any());
    }

    @Test
    void deliversTheNewerMessageWhenOneArrivesWhileTheOlderIsBeingDelivered() {
      ChannelMessage newer =
          new ChannelMessage(
              "deployed", "ABC-42", "p3", "", "p3 is live again", Attempt.untracked());
      doAnswer(
              _ -> {
                posts.post(TEAM, newer);
                return new Delivery.Delivered();
              })
          .doReturn(new Delivery.Delivered())
          .when(driver)
          .deliver(any(), any());
      posts.post(TEAM, DEPLOYED);

      verify(driver).deliver(TEAM, newer);
    }
  }

  @Nested
  class DriverRouting {
    @Test
    void postsThroughTheDriverOfTheAddressesKindOnly() {
      ChannelDriver desktop = mock(ChannelDriver.class);
      when(desktop.kind()).thenReturn("desktop");

      new ChannelPosts(List.of(desktop, driver), reach, Runnable::run, retries)
          .post(TEAM, DEPLOYED);

      verify(desktop, never()).deliver(any(), any());
    }

    @Test
    void failsThePostWhenNoDriverHasTheChannelsKind() {
      new ChannelPosts(List.of(), reach, Runnable::run, retries).post(TEAM, DEPLOYED);

      verify(reach)
          .marked(
              new ReachLost(
                      "notification",
                      "team/deployed",
                      List.of(),
                      "team cannot tell deployed: no driver of kind teams")
                  .withNeed(ReachNeed.OPTIONAL));
    }

    @Test
    void logsOneWarnNotificationNotDeliveredNoMatterHowOftenItIsTried() {
      doThrow(new PortFailure("HTTP 500")).when(driver).deliver(any(), any());
      ArgumentCaptor<Runnable> retry = ArgumentCaptor.forClass(Runnable.class);
      try (FakeLogCapture log = new FakeLogCapture(ChannelPosts.class)) {
        posts.post(TEAM, DEPLOYED);
        verify(retries).schedule(retry.capture(), eq(10L), eq(TimeUnit.SECONDS));
        assertThat(log.events())
            .filteredOn(event -> "notification not delivered".equals(event.getMessage()))
            .hasSize(1);
        retry.getValue().run();

        assertThat(log.events())
            .filteredOn(event -> "notification not delivered".equals(event.getMessage()))
            .singleElement()
            .satisfies(event ->
                assertThat(event.getKeyValuePairs())
                    .extracting(pair -> pair.key + "=" + pair.value)
                    .containsExactly(
                        "channel=team",
                        "point=deployed",
                        "task=ABC-42",
                        "cause=HTTP 500",
                        "effect=tried again until it lands"));
      }
    }
  }
}
