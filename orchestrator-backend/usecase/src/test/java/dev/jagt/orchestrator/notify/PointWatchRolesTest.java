package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestPointWatchBuilder.pointWatch;
import static dev.jagt.orchestrator.notify.TestRoutedConfigBuilder.routedConfig;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PointWatchRolesTest {

  @TempDir private Path root;
  private final FakeChannelDriver driver = new FakeChannelDriver();
  private final ScheduledExecutorService timer = mock(ScheduledExecutorService.class);
  private final NextMove next = mock(NextMove.class);
  private final ConfigService config =
      routedConfig()
          .withPoints(List.of("acceptance-passed", "stopped"))
          .withRoutes(List.of(new RouteDef("ops", "{title}", "{body}", null, null)))
          .build();
  private final TaskState inProgress =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
  private final TaskState stalled =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
          .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.STALLED, 7L, "same round")))
          .build();
  private StateService state;

  @BeforeEach
  void aStateOfItsOwn() {
    state = stateService().withRoot(root).build();
  }

  @Test
  void tellsInstalledRolePassedOnceWhenItsRecordGainsPassedSha() throws Exception {
    Files.createDirectories(root.resolve("roles/acceptance"));
    Files.copy(
        Path.of("../../roles/acceptance/role.yml.dist"),
        root.resolve("roles/acceptance/role.yml.dist"));
    PointWatch installed = pointWatch().withRoot(root).build(state, driver, config, timer, next);
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED).build());
    installed.sweep();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .work(wb -> wb.roles(Map.of("acceptance", RoleRecord.defaults().withPassed("tipA"))))
            .build());

    installed.sweep();
    installed.sweep();

    assertThat(driver.delivered())
        .extracting(ChannelMessage::point, ChannelMessage::title, ChannelMessage::text)
        .containsExactly(tuple("acceptance-passed", "acceptance passed", "tipA"));
  }

  @Test
  void tellsStopTheHumanKeepsToLiftOnce() {
    PointWatch lifting =
        pointWatch()
            .withRoot(root)
            .withProfile(new Arbiter.Profile(MasterMode.ACT, Set.of("lift")))
            .build(state, driver, config, timer, next);
    state.putTask("ABC-1", inProgress);
    lifting.sweep();
    state.putTask("ABC-1", stalled);

    lifting.sweep();

    assertThat(driver.delivered())
        .extracting(ChannelMessage::point, ChannelMessage::title, ChannelMessage::text)
        .containsExactly(tuple("stopped", "stopped", "STALLED@7"));
  }

  @Test
  void tellsNothingOfStopTheMasterHolds() {
    PointWatch holding =
        pointWatch()
            .withRoot(root)
            .withProfile(new Arbiter.Profile(MasterMode.ACT, Set.of()))
            .build(state, driver, config, timer, next);
    state.putTask("ABC-1", inProgress);
    holding.sweep();
    state.putTask("ABC-1", stalled);

    holding.sweep();

    assertThat(driver.delivered()).isEmpty();
  }

  @Test
  void tellsAnAskOncePerStampAndAgainOnTheNextStamp() {
    PointWatch asking = pointWatch().withRoot(root).build(state, driver, config, timer, next);
    state.putTask("ABC-1", inProgress);
    asking.sweep();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.session(Session.defaults().withAskedAt(4_000)))
            .build());

    asking.sweep();
    asking.sweep();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.session(Session.defaults().withAskedAt(9_000)))
            .build());
    asking.sweep();

    assertThat(driver.delivered())
        .extracting(ChannelMessage::text)
        .containsExactly("ask@4000", "ask@9000");
  }
}
