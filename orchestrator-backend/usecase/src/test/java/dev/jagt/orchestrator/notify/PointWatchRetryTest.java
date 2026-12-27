package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestPointTaskBuilder.pointTask;
import static dev.jagt.orchestrator.notify.TestPointWatchBuilder.pointWatch;
import static dev.jagt.orchestrator.notify.TestRoutedConfigBuilder.routedConfig;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import java.nio.file.Path;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class PointWatchRetryTest {

  @TempDir private Path root;
  private final FakeChannelDriver driver = new FakeChannelDriver();
  private final ScheduledExecutorService timer = mock(ScheduledExecutorService.class);
  private final TaskState approved = pointTask().build();
  private final TaskState deployed = pointTask().withStatus(TaskStatus.DEPLOYED).build();

  @Test
  @Tag("scenario:notification-routing/a-retry-is-asked-for")
  void triesAgainAfterTenSecondsWithTheSameKeyAndTheNextAttempt() {
    StateService state = stateService().withRoot(root).build();
    driver.answering(new Delivery.Failed(true, "busy"));
    PointWatch watch =
        pointWatch()
            .withRoot(root)
            .build(state, driver, routedConfig().build(), timer, mock(NextMove.class));

    state.putTask("ABC-1", approved);
    watch.sweep();
    state.putTask("ABC-1", deployed);
    watch.sweep();
    ArgumentCaptor<Runnable> retry = ArgumentCaptor.forClass(Runnable.class);
    verify(timer).schedule(retry.capture(), eq(10L), eq(TimeUnit.SECONDS));
    retry.getValue().run();

    assertThat(driver.delivered())
        .extracting(message -> message.attempt().number())
        .containsExactly(1, 2);
    assertThat(driver.delivered().get(1).attempt().deliveryKey())
        .isEqualTo(driver.delivered().get(0).attempt().deliveryKey());
    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().due()).isEmpty();
  }

  @Test
  void treatsChannelThatThrowsAsFailureToRetry() {
    StateService state = stateService().withRoot(root).build();
    FakeChannelDriver throwing =
        new FakeChannelDriver() {
          @Override
          public Delivery deliver(ChannelAddress address, ChannelMessage message) {
            throw new PortFailure("socket closed");
          }
        };
    PointWatch throwingWatch =
        pointWatch()
            .withRoot(root)
            .build(state, throwing, routedConfig().build(), timer, mock(NextMove.class));

    state.putTask("ABC-1", approved);
    throwingWatch.sweep();
    state.putTask("ABC-1", deployed);
    throwingWatch.sweep();

    verify(timer).schedule(any(Runnable.class), eq(10L), eq(TimeUnit.SECONDS));
  }
}
