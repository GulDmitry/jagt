package dev.jagt.orchestrator.notify.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ChannelLanesTest {

  private final List<String> order = new ArrayList<>();
  private final List<Runnable> sharedPool = new ArrayList<>();
  private final List<Runnable> modelPool = new ArrayList<>();
  private final Executor inline = Runnable::run;
  private final ScheduledExecutorService timer = mock(ScheduledExecutorService.class);

  @Test
  @Tag("scenario:notification-routing/two-points-reach-one-channel")
  void startsTheSecondDeliveryOfOneChannelAfterTheFirstEnded() {
    ChannelLanes lanes = new ChannelLanes(inline, inline, timer);

    lanes.run(
        "chat",
        "fake",
        () -> {
          order.add("first starts");
          lanes.run("chat", "fake", () -> order.add("second"));
          order.add("first ends");
        });

    assertThat(order).containsExactly("first starts", "first ends", "second");
  }

  @Test
  void runsAnotherChannelWhileOneChannelsDeliveryGoes() {
    ChannelLanes lanes = new ChannelLanes(inline, inline, timer);

    lanes.run(
        "chat",
        "fake",
        () -> {
          order.add("chat starts");
          lanes.run("desktop", "fake", () -> order.add("desktop"));
          order.add("chat ends");
        });

    assertThat(order).containsExactly("chat starts", "desktop", "chat ends");
  }

  @Test
  void startsTheDeliveriesWaitingBehindOneThatThrew() {
    ChannelLanes lanes = new ChannelLanes(sharedPool::add, modelPool::add, timer);
    lanes.run(
        "chat",
        "fake",
        () -> {
          throw new IllegalStateException("the first delivery broke");
        });
    lanes.run("chat", "fake", () -> order.add("second"));

    assertThatThrownBy(() -> sharedPool.getFirst().run()).isInstanceOf(IllegalStateException.class);

    assertThat(sharedPool).hasSize(2);
    sharedPool.getLast().run();
    assertThat(order).containsExactly("second");
  }

  @Test
  void triesTheLaneAgainTenSecondsAfterItsPoolWasFull() {
    Executor full = mock(Executor.class);
    doThrow(new RejectedExecutionException("full"))
        .doAnswer(call -> {
          call.<Runnable>getArgument(0).run();
          return null;
        })
        .when(full)
        .execute(any());
    ChannelLanes lanes = new ChannelLanes(full, full, timer);
    lanes.run("chat", "fake", () -> order.add("chat"));
    ArgumentCaptor<Runnable> again = ArgumentCaptor.forClass(Runnable.class);
    verify(timer).schedule(again.capture(), eq(10L), eq(TimeUnit.SECONDS));
    assertThat(order).isEmpty();

    again.getValue().run();

    assertThat(order).containsExactly("chat");
  }

  @Test
  @Tag("scenario:notification-routing/a-slow-model-channel")
  void runsModelChannelOnLaneOfItsOwnNeverOnThePoolOfTheOthers() {
    ChannelLanes lanes = new ChannelLanes(sharedPool::add, modelPool::add, timer);

    lanes.run("chat", "model", () -> order.add("chat"));
    lanes.run("desktop", "desktop", () -> order.add("desktop"));

    assertThat(modelPool).hasSize(1);
    assertThat(sharedPool).hasSize(1);
    sharedPool.getFirst().run();
    assertThat(order).containsExactly("desktop");
  }
}
