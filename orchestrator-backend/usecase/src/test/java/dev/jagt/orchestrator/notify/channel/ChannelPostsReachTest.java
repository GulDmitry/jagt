package dev.jagt.orchestrator.notify.channel;

import static dev.jagt.orchestrator.notify.channel.ChannelPostsWorldModel.DEPLOYED;
import static dev.jagt.orchestrator.notify.channel.ChannelPostsWorldModel.TEAM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ChannelPostsReachTest {

  private final ChannelPostsWorldModel world = ChannelPostsWorldModel.of();
  private final ChannelDriver driver = world.driver();
  private final Reach reach = world.reach();
  private final ScheduledExecutorService retries = world.retries();
  private final ChannelPosts posts = world.posts();

  @Test
  void marksTheBoardNamingChannelPointAndCauseWhenThePostDoesNotLand() {
    doThrow(new PortFailure("HTTP 500")).when(driver).deliver(any(), any());

    posts.post(TEAM, DEPLOYED);

    verify(reach)
        .marked(
            new ReachLost(
                    "notification",
                    "team/deployed",
                    List.of(),
                    "team cannot tell deployed: HTTP 500")
                .withNeed(ReachNeed.OPTIONAL));
    verify(reach, never()).reached(any(), any());
  }

  @Test
  void marksTheBoardOptionalAndRaisesNoOtherMarkWhenTheChannelRejectsItsToken() {
    doThrow(new PortFailure("HTTP 401 Unauthorized")).when(driver).deliver(any(), any());

    posts.post(TEAM, DEPLOYED);

    verify(reach)
        .marked(
            new ReachLost(
                    "notification",
                    "team/deployed",
                    List.of(),
                    "team cannot tell deployed: HTTP 401 Unauthorized")
                .withNeed(ReachNeed.OPTIONAL));
    verify(reach, never()).lost(any());
  }

  @Test
  void keepsOnePendingPostPerChannelPointAndTaskWhileItFails() {
    doThrow(new PortFailure("HTTP 500")).when(driver).deliver(any(), any());

    posts.post(TEAM, DEPLOYED);
    posts.post(TEAM, DEPLOYED);
    posts.post(TEAM, DEPLOYED);

    verify(driver, times(1)).deliver(any(), any());
    verify(retries, times(1)).schedule(any(Runnable.class), anyLong(), any());
  }

  @Test
  void triesAgainAndMarksTheBoardWhenTheDeliveryBacklogIsFull() {
    ArgumentCaptor<Runnable> retry = ArgumentCaptor.forClass(Runnable.class);
    java.util.concurrent.atomic.AtomicBoolean full =
        new java.util.concurrent.atomic.AtomicBoolean(true);
    ChannelPosts backedUp =
        new ChannelPosts(
            List.of(driver),
            reach,
            task -> {
              if (full.get()) {
                throw new RejectedExecutionException("full");
              }
              task.run();
            },
            retries);

    backedUp.post(TEAM, DEPLOYED);
    verify(retries).schedule(retry.capture(), eq(10L), eq(TimeUnit.SECONDS));
    verify(reach)
        .marked(
            new ReachLost(
                    "notification",
                    "team/deployed",
                    List.of(),
                    "team cannot tell deployed: channel backed up")
                .withNeed(ReachNeed.OPTIONAL));
    full.set(false);
    retry.getValue().run();

    verify(driver).deliver(TEAM, DEPLOYED);
    verify(reach).reached("notification", "team/deployed");
  }

  @Test
  void warnsOnceInTotalWhenPostFailsAndBoardHeadStandsMarked() {
    doThrow(new PortFailure("HTTP 500")).when(driver).deliver(any(), any());
    ReachLedger ledger = new ReachLedger();
    try (FakeLogCapture log = new FakeLogCapture("dev.jagt.orchestrator")) {
      new ChannelPosts(List.of(driver), ledger, Runnable::run, retries).post(TEAM, DEPLOYED);

      assertThat(log.events())
          .filteredOn(event -> event.getLevel() == Level.WARN)
          .extracting(ILoggingEvent::getMessage)
          .containsExactly("notification not delivered");
      assertThat(ledger.standing()).extracting(ReachLost::host).containsExactly("team/deployed");
    }
  }
}
