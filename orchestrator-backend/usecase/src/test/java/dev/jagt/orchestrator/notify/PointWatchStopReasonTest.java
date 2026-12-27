package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestChannelDefBuilder.channelDef;
import static dev.jagt.orchestrator.notify.TestPointWatchBuilder.pointWatch;
import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PointWatchStopReasonTest {

  @ParameterizedTest
  @CsvSource({
    "BUDGET,stopped-budget,stopped-budget,stopped budget,BUDGET@7",
    "PROTECTED_PATH,stopped,stopped,stopped,PROTECTED_PATH@7",
    "STALLED,stopped-loop,stopped-loop,stopped loop,STALLED@7"
  })
  @Tag("scenario:notification-routing/a-reason-nobody-routes")
  void tellsStopAtItsReasonPointWhereRoutedElseAtStoppedOnce(
      TaskStop.Trigger trigger,
      String routedPoint,
      String toldPoint,
      String toldTitle,
      String toldKey,
      @TempDir Path root) {
    FakeChannelDriver driver = new FakeChannelDriver();
    StateService state = stateService().withRoot(root).build();
    ConfigFile routing =
        ConfigFile.defaults()
            .withNotifications(
                NotificationsConfig.defaults()
                    .withChannels(
                        Map.of("ops", channelDef().withKind(FakeChannelDriver.KIND).build()))
                    .withPoints(
                        Map.of(
                            routedPoint,
                            List.of(new RouteDef("ops", "{title}", "{body}", null, null)))));
    PointWatch watch =
        pointWatch()
            .withRoot(root)
            .withProfile(new Arbiter.Profile(MasterMode.ACT, Set.of("lift")))
            .build(
                state,
                driver,
                fixedConfigService().withConfig(routing).build(),
                mock(ScheduledExecutorService.class),
                mock(NextMove.class));
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    watch.sweep();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(trigger, 7L, "evidence")))
            .build());

    watch.sweep();
    watch.sweep();

    assertThat(driver.delivered())
        .extracting(
            ChannelMessage::point,
            ChannelMessage::taskId,
            ChannelMessage::title,
            ChannelMessage::text)
        .containsExactly(tuple(toldPoint, "ABC-1", toldTitle, toldKey));
  }
}
