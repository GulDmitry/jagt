package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestPointTaskBuilder.pointTask;
import static dev.jagt.orchestrator.notify.TestPointWatchBuilder.pointWatch;
import static dev.jagt.orchestrator.notify.TestRoutedConfigBuilder.routedConfig;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.notify.delivery.DeliveryReports;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import dev.jagt.orchestrator.testing.FakeReach;
import java.nio.file.Path;
import java.util.concurrent.ScheduledExecutorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PointWatchMarkTest {

  @TempDir private Path root;
  private final FakeChannelDriver driver = new FakeChannelDriver();
  private final FakeReach reach = new FakeReach();
  private final ScheduledExecutorService timer = mock(ScheduledExecutorService.class);
  private final TaskState approved = pointTask().build();
  private final TaskState deployed = pointTask().withStatus(TaskStatus.DEPLOYED).build();
  private StateService state;
  private PointWatch watch;

  @BeforeEach
  void aStateOfItsOwn() {
    state = stateService().withRoot(root).build();
    watch =
        pointWatch()
            .withRoot(root)
            .withReach(reach)
            .build(state, driver, routedConfig().build(), timer, mock(NextMove.class));
  }

  @Test
  @Tag("scenario:notification-routing/a-retry-is-not-asked-for")
  void settlesAtOnceWithOneWarnAndOneMarkWhenTheAnswerAsksForNoRetry() {
    driver.answering(new Delivery.Failed(false, "answer invalid"));

    try (FakeLogCapture log = new FakeLogCapture(DeliveryReports.class)) {
      state.putTask("ABC-1", approved);
      watch.sweep();
      state.putTask("ABC-1", deployed);
      watch.sweep();

      assertThat(log.events())
          .filteredOn(event -> "notification not delivered".equals(event.getMessage()))
          .singleElement()
          .satisfies(event ->
              assertThat(event.getKeyValuePairs())
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains(
                      "channel=chat", "point=deployed", "task=ABC-1", "cause=answer invalid"));
    }
    verify(timer, never()).schedule(any(Runnable.class), anyLong(), any());
    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().due()).isEmpty();
    assertThat(reach.standing()).extracting(ReachLost::host).containsExactly("chat");
  }

  @Test
  @Tag("scenario:notification-routing/the-channel-works-again")
  void endsTheMarkWhenLaterDeliveryToTheChannelAnswersDelivered() {
    driver.answering(new Delivery.Failed(false, "answer invalid"), new Delivery.Delivered());
    state.putTask("ABC-1", approved);
    watch.sweep();
    state.putTask("ABC-1", deployed);
    watch.sweep();
    assertThat(reach.standing()).hasSize(1);

    state.putTask("ABC-2", approved);
    watch.sweep();
    state.putTask("ABC-2", deployed);
    watch.sweep();

    assertThat(reach.standing()).isEmpty();
  }

  @Test
  void keepsTheMarkWhenLaterDeliveryToTheChannelIsSkipped() {
    driver.answering(
        new Delivery.Failed(false, "answer invalid"), new Delivery.Skipped("already posted"));
    state.putTask("ABC-1", approved);
    watch.sweep();
    state.putTask("ABC-1", deployed);
    watch.sweep();

    state.putTask("ABC-2", approved);
    watch.sweep();
    state.putTask("ABC-2", deployed);
    watch.sweep();

    assertThat(reach.standing()).hasSize(1);
    assertThat(state.task("ABC-2").orElseThrow().round().toldOrNone().due()).isEmpty();
  }
}
