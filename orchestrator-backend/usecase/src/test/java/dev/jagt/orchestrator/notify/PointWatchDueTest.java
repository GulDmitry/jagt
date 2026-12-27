package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestPointTaskBuilder.pointTask;
import static dev.jagt.orchestrator.notify.TestPointWatchBuilder.pointWatch;
import static dev.jagt.orchestrator.notify.TestRoutedConfigBuilder.routedConfig;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.notify.delivery.DeliveryReports;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ToldOnce.Due;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class PointWatchDueTest {

  @TempDir private Path root;
  private final FakeChannelDriver driver = new FakeChannelDriver();
  private final ScheduledExecutorService timer = mock(ScheduledExecutorService.class);
  private final TaskState approved = pointTask().build();
  private final TaskState deployed = pointTask().withStatus(TaskStatus.DEPLOYED).build();
  private StateService state;

  @BeforeEach
  void aStateOfItsOwn() {
    state = stateService().withRoot(root).build();
  }

  @Test
  @Tag("scenario:notification-routing/the-point-no-longer-stands-at-send")
  void dropsTheDeliveryWithoutCallingTheChannelWhenThePointNoLongerStands() {
    driver.answering(new Delivery.Failed(true, "busy"));
    var config = routedConfig().build();
    PointWatch watch =
        pointWatch().withRoot(root).build(state, driver, config, timer, mock(NextMove.class));
    state.putTask("ABC-1", approved);
    watch.sweep();
    state.putTask("ABC-1", deployed);
    watch.sweep();
    ArgumentCaptor<Runnable> retry = ArgumentCaptor.forClass(Runnable.class);
    verify(timer).schedule(retry.capture(), anyLong(), any(TimeUnit.class));
    state.putTask("ABC-1", approved.withRound(_ -> state.task("ABC-1").orElseThrow().round()));

    try (FakeLogCapture log = new FakeLogCapture(DeliveryReports.class)) {
      retry.getValue().run();

      assertThat(log.events())
          .filteredOn(event -> "notification dropped".equals(event.getMessage()))
          .singleElement()
          .satisfies(event ->
              assertThat(event.getKeyValuePairs())
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("channel=chat", "point=deployed"));
    }
    assertThat(driver.delivered()).hasSize(1);
    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().due()).isEmpty();
  }

  @Test
  @Tag("scenario:notification-routing/a-restart-with-a-delivery-due")
  @Tag("scenario:notification-routing/a-restart-between-a-post-and-its-answer")
  void sendsDueDeliveryOnceAfterRestartWithTheSameKey() {
    driver.answering(new Delivery.Failed(true, "answer unknown"));
    var config = routedConfig().build();
    PointWatch watch =
        pointWatch().withRoot(root).build(state, driver, config, timer, mock(NextMove.class));
    state.putTask("ABC-1", approved);
    watch.sweep();
    state.putTask("ABC-1", deployed);
    watch.sweep();
    FakeChannelDriver afterRestart = new FakeChannelDriver();
    PointWatch restarted =
        pointWatch().withRoot(root).build(state, afterRestart, config, timer, mock(NextMove.class));

    restarted.sweep();
    restarted.sweep();

    assertThat(afterRestart.delivered()).hasSize(1);
    assertThat(afterRestart.delivered().getFirst().attempt().deliveryKey())
        .isEqualTo(driver.delivered().getFirst().attempt().deliveryKey())
        .startsWith("ABC-1:deployed:chat:");
  }

  @Test
  @Tag("scenario:notification-routing/two-channels-one-settled")
  void keepsOnlyTheChannelThatDidNotSettleDue() {
    driver.answering(new Delivery.Delivered(), new Delivery.Failed(true, "busy"));
    var config =
        routedConfig()
            .withRoutes(
                List.of(
                    new RouteDef("desktop", "banner", "x", null, null),
                    new RouteDef("chat", "chat line", "x", null, null)))
            .build();
    PointWatch watch =
        pointWatch().withRoot(root).build(state, driver, config, timer, mock(NextMove.class));
    state.putTask("ABC-1", approved);
    watch.sweep();
    state.putTask("ABC-1", deployed);
    watch.sweep();
    FakeChannelDriver afterRestart = new FakeChannelDriver();

    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().due())
        .extracting(Due::channel)
        .containsExactly("chat");
    pointWatch()
        .withRoot(root)
        .build(state, afterRestart, config, timer, mock(NextMove.class))
        .sweep();

    assertThat(afterRestart.delivered())
        .extracting(ChannelMessage::title)
        .containsExactly("chat line");
  }
}
