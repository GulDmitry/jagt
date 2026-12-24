package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestPointWatchBuilder.pointWatch;
import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.port.channel.NotificationSink;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PointWatchStopReasonTest {

  @ParameterizedTest
  @CsvSource({
    "DESIGN,stopped-design,stopped-design,stopped design,DESIGN@7",
    "BUDGET,stopped,stopped,stopped,BUDGET@7",
    "STALLED,stopped-loop,stopped-loop,stopped loop,STALLED@7"
  })
  @Tag("scenario:notification-routing/a-design-stop-is-routed-to-its-role")
  @Tag("scenario:notification-routing/a-reason-nobody-routes")
  void tellsStopAtItsReasonPointWhereRoutedElseAtStoppedOnce(
      TaskStop.Trigger trigger,
      String routedPoint,
      String toldPoint,
      String toldTitle,
      String toldKey,
      @TempDir Path root) {
    NotificationSink notifications = mock(NotificationSink.class);
    StateService state = stateService().withRoot(root).build();
    ConfigFile routing =
        ConfigFile.defaults()
            .withNotifications(
                NotificationsConfig.defaults()
                    .withPoints(Map.of(routedPoint, List.of(new RouteDef("desktop", "t", "x")))));
    PointWatch watch =
        pointWatch()
            .withRoot(root)
            .withProfile(new Arbiter.Profile(MasterMode.ACT, Set.of("lift")))
            .build(state, notifications, fixedConfigService().withConfig(routing).build());
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    watch.sweep();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(trigger, 7L, "evidence")))
            .build());

    watch.sweep();
    watch.sweep();

    verify(notifications, times(1))
        .send(Notification.fromAgent(toldPoint, "ABC-1", toldTitle, toldKey));
    verifyNoMoreInteractions(notifications);
  }
}
