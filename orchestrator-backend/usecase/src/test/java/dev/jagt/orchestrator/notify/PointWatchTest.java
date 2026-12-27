package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestPointWatchBuilder.pointWatch;
import static dev.jagt.orchestrator.notify.TestRoutedConfigBuilder.routedConfig;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.port.StateEvents.StateWritten;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PointWatchTest {

  @TempDir private Path root;
  private final FakeChannelDriver driver = new FakeChannelDriver();
  private final ScheduledExecutorService timer = mock(ScheduledExecutorService.class);
  private final NextMove next = mock(NextMove.class);
  private final ConfigService config =
      routedConfig()
          .withPoints(List.of("request-opened", "deployed", "done"))
          .withRoutes(List.of(new RouteDef("ops", "{title}", "{body}", null, null)))
          .build();
  private StateService state;
  private PointWatch watch;

  @BeforeEach
  void stateAndWatchTellingTheFakeChannel() {
    state = stateService().withRoot(root).build();
    watch = pointWatch().withRoot(root).build(state, driver, config, timer, next);
  }

  @Test
  void tellsNobodyWhatStandsWhenTheFirstReadComes() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(
                List.of(
                    TaskRepo.of("proj", "/wt").withMrUrl("https://host/proj/-/merge_requests/7")))
            .build());

    watch.sweep();

    assertThat(driver.delivered()).isEmpty();
  }

  @Test
  void tellsNothingOnLaterReadsOfWhatStoodAtTheFirstRead() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(
                List.of(
                    TaskRepo.of("proj", "/wt").withMrUrl("https://host/proj/-/merge_requests/7")))
            .build());
    watch.sweep();

    watch.sweep();

    assertThat(driver.delivered()).isEmpty();
  }

  @Test
  void tellsRequestOpeningOnceNamingIt() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build());
    watch.sweep();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(
                List.of(
                    TaskRepo.of("proj", "/wt").withMrUrl("https://host/proj/-/merge_requests/7")))
            .build());

    watch.sweep();
    watch.sweep();

    assertThat(driver.delivered())
        .extracting(
            ChannelMessage::point,
            ChannelMessage::taskId,
            ChannelMessage::title,
            ChannelMessage::text)
        .containsExactly(
            tuple(
                Point.REQUEST_OPENED.id(),
                "ABC-1",
                "request opened",
                "https://host/proj/-/merge_requests/7"));
  }

  @Test
  void tellsDeployLandingOnce() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED).build());
    watch.sweep();
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    watch.sweep();
    watch.sweep();

    assertThat(driver.delivered())
        .extracting(ChannelMessage::point, ChannelMessage::title)
        .containsExactly(tuple(Point.DEPLOYED.id(), "deployed"));
  }

  @Test
  void tellsPointPersistedWriteAnnouncesWithoutWaitingForSweep() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED).build());
    watch.sweep();
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE).build());

    watch.observe(new StateWritten(Map.of(), state.tasks()));

    assertThat(driver.delivered())
        .extracting(ChannelMessage::point, ChannelMessage::title, ChannelMessage::text)
        .containsExactly(tuple(Point.DONE.id(), "done", "done"));
  }

  @Test
  void tellsDeployLandingOnceWhenWriteEventCarriesSnapshotFromBeforeItWasTold() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED).build());
    watch.sweep();
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());
    Map<String, TaskState> beforeItWasTold = state.tasks();
    watch.sweep();

    watch.observe(new StateWritten(Map.of(), beforeItWasTold));

    assertThat(driver.delivered())
        .extracting(ChannelMessage::point)
        .containsExactly(Point.DEPLOYED.id());
  }
}
