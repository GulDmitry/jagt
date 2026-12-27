package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestPointTaskBuilder.pointTask;
import static dev.jagt.orchestrator.notify.TestPointWatchBuilder.pointWatch;
import static dev.jagt.orchestrator.notify.TestRoutedConfigBuilder.routedConfig;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class PointWatchDefaultWindowTest {

  @TempDir private Path root;
  private final FakeClock clock = new FakeClock();
  private final ScheduledExecutorService timer = mock(ScheduledExecutorService.class);
  private final NextMove next = mock(NextMove.class, RETURNS_DEEP_STUBS);

  @ParameterizedTest
  @CsvSource({"model,1,0", "fake,2,1"})
  @Tag("scenario:notification-routing/a-slow-model-channel")
  void endsRetriesAfterThirtyMinutesOnlyForModelChannelWithNoWindowWritten(
      String kind, int schedules, int dueLeft) {
    StateService state = stateService().withRoot(root).build();
    FakeChannelDriver driver =
        new FakeChannelDriver(kind)
            .answering(new Delivery.Failed(true, "busy"), new Delivery.Failed(true, "busy"));
    PointWatch watch =
        pointWatch()
            .withRoot(root)
            .withClock(clock)
            .build(state, driver, routedConfig().withKind(kind).build(), timer, next);
    state.putTask("ABC-1", pointTask().build());
    watch.sweep();
    state.putTask("ABC-1", pointTask().withStatus(TaskStatus.DEPLOYED).build());
    watch.sweep();
    ArgumentCaptor<Runnable> retry = ArgumentCaptor.forClass(Runnable.class);
    verify(timer).schedule(retry.capture(), eq(10L), eq(TimeUnit.SECONDS));
    clock.advance(Duration.ofMinutes(31));

    retry.getValue().run();

    verify(timer, times(schedules)).schedule(any(Runnable.class), anyLong(), any());
    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().due()).hasSize(dueLeft);
  }
}
