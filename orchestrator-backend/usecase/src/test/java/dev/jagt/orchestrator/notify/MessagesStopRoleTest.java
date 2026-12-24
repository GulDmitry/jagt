package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.notify.Routes.Routed;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.StopDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class MessagesStopRoleTest {

  private static final ChannelAddress DESKTOP =
      new ChannelAddress("desktop", "desktop", "", List.of());

  @Test
  @Tag("scenario:notification-routing/a-design-stop-is-routed-to-its-role")
  void fillsWhoWithRoleConfiguredForStopsReason() {
    ConfigService config =
        fixedConfigService()
            .withConfig(
                ConfigFile.defaults()
                    .withNotifications(
                        new NotificationsConfig(
                            null, null, Map.of("design", new StopDef("design approver")))))
            .build();
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.DESIGN, 1L, "which store")))
            .build();
    Notification sent =
        Notification.fromAgent("stopped-design", "ABC-42", "stopped design", "DESIGN@1");

    ChannelMessage message =
        new Messages(new BoardUrl("8290", ""), mock(NextMove.class), config)
            .of(new Routed(DESKTOP, "", "{who}"), sent, Optional.of(task));

    assertThat(message.text()).isEqualTo("design approver");
  }

  @Test
  void fillsWhoEmptyWhereStopsReasonHasNoRole() {
    ConfigService config = fixedConfigService().build();
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.BUDGET, 1L, "spent")))
            .build();
    Notification sent = Notification.fromAgent("stopped", "ABC-42", "stopped", "BUDGET@1");

    ChannelMessage message =
        new Messages(new BoardUrl("8290", ""), mock(NextMove.class), config)
            .of(new Routed(DESKTOP, "", "[{who}]"), sent, Optional.of(task));

    assertThat(message.text()).isEqualTo("[]");
  }
}
