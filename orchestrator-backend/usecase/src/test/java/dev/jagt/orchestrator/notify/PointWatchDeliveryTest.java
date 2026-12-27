package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestPointTaskBuilder.pointTask;
import static dev.jagt.orchestrator.notify.TestPointWatchBuilder.pointWatch;
import static dev.jagt.orchestrator.notify.TestRoutedConfigBuilder.routedConfig;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PointWatchDeliveryTest {

  private static final String REQUEST = "https://host.example/mr/1";

  @TempDir private Path root;
  private final FakeChannelDriver driver = new FakeChannelDriver();
  private final ScheduledExecutorService timer = mock(ScheduledExecutorService.class);
  private final NextMove next = mock(NextMove.class);
  private final TaskState approved = pointTask().build();
  private final TaskState deployed = pointTask().withStatus(TaskStatus.DEPLOYED).build();
  private final TaskState withRequest =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
          .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl(REQUEST)))
          .build();
  private StateService state;

  @BeforeEach
  void aStateOfItsOwn() {
    state = stateService().withRoot(root).build();
  }

  @Test
  @Tag("scenario:notification-routing/one-point-two-channels")
  void tellsEachChannelItsOwnTextOnceAndNothingAgainAfterRestart() {
    ConfigService config =
        routedConfig()
            .withRoutes(
                List.of(
                    new RouteDef("desktop", "banner", "{sha}", null, null),
                    new RouteDef("chat", "chat line", "{board}", null, null)))
            .build();
    PointWatch watch = pointWatch().withRoot(root).build(state, driver, config, timer, next);
    state.putTask("ABC-1", approved);
    watch.sweep();
    state.putTask("ABC-1", deployed);

    watch.sweep();
    watch.sweep();
    FakeChannelDriver afterRestart = new FakeChannelDriver();
    pointWatch().withRoot(root).build(state, afterRestart, config, timer, next).sweep();

    assertThat(driver.delivered())
        .extracting(ChannelMessage::title)
        .containsExactlyInAnyOrder("banner", "chat line");
    assertThat(afterRestart.delivered()).isEmpty();
  }

  @Test
  @Tag("scenario:notification-routing/the-condition-holds-later")
  void makesTheDeliveryDueOnceTheConditionHoldsAndNotBefore() {
    ConfigService config =
        routedConfig()
            .withRoutes(List.of(new RouteDef("chat", "t", "x", Map.of("request", "present"), null)))
            .build();
    PointWatch watch = pointWatch().withRoot(root).build(state, driver, config, timer, next);
    state.putTask("ABC-1", approved);
    watch.sweep();
    state.putTask("ABC-1", deployed);
    watch.sweep();
    assertThat(driver.delivered()).isEmpty();
    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().due()).isEmpty();

    state.putTask("ABC-1", withRequest);
    watch.sweep();
    watch.sweep();

    assertThat(driver.delivered()).hasSize(1);
  }

  @Test
  @Tag("scenario:notification-routing/a-value-cannot-be-read")
  void makesNoDeliveryDueWhereTheValueOfTheConditionCannotBeRead() {
    ConfigService config =
        routedConfig()
            .withRoutes(
                List.of(new RouteDef("chat", "t", "x", Map.of("requestTitle", "present"), null)))
            .build();
    PointWatch watch = pointWatch().withRoot(root).build(state, driver, config, timer, next);
    state.putTask("ABC-1", approved);
    watch.sweep();
    state.putTask("ABC-1", withRequest);

    watch.sweep();

    assertThat(driver.delivered()).isEmpty();
    assertThat(state.task("ABC-1").orElseThrow().round().toldOrNone().due()).isEmpty();
  }
}
