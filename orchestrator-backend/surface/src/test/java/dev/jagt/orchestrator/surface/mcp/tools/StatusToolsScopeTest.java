package dev.jagt.orchestrator.surface.mcp.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.report.MessageContexts;
import dev.jagt.orchestrator.service.report.OwnStatusReports;
import dev.jagt.orchestrator.surface.mcp.ToolHandler;
import dev.jagt.orchestrator.surface.mcp.refusal.CallerScope;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class StatusToolsScopeTest {

  @Test
  void refusesStatusUpdateAimedAtSiblingTask() {
    StateService stateService = mock(StateService.class);
    AgentStatusReports statusReports = mock(AgentStatusReports.class);
    when(stateService.canonicalTaskId("OTHER-1")).thenReturn("OTHER-1");
    OwnStatusReports ownReports = mock(OwnStatusReports.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new StatusTools(
            statusReports,
            mock(MessageContexts.class),
            ownReports,
            new CallerScope(stateService),
            mock(Notifications.class))
        .declare(registered);
    ToolHandler handler = registered.handlers().get("update_agent_status");

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(
                    new JsonMapper().readTree("{\"status\":\"DONE\",\"taskId\":\"OTHER-1\"}"),
                    "MINE-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("only act on their own task");
    verifyNoInteractions(statusReports, ownReports);
  }

  @Test
  void letsAnAgentReportOnItsOwnTaskWithoutNamingIt() {
    AgentStatusReports statusReports = mock(AgentStatusReports.class);
    OwnStatusReports ownReports = mock(OwnStatusReports.class);
    when(ownReports.contextFor(any(), any())).thenReturn(MessageContext.NONE);
    FakeToolRegistry registered = new FakeToolRegistry();
    new StatusTools(
            statusReports,
            mock(MessageContexts.class),
            ownReports,
            new CallerScope(mock(StateService.class)),
            mock(Notifications.class))
        .declare(registered);
    ToolHandler handler = registered.handlers().get("update_agent_status");
    when(ownReports.report(argThat(said -> "IN_PROGRESS".equals(said.status())), eq("MINE-1")))
        .thenReturn("recorded for MINE-1");

    String answered =
        Objects.requireNonNull(handler)
            .call(
                new JsonMapper()
                    .readTree(
                        "{\"status\":\"IN_PROGRESS\",\"message\":\"working\",\"why\":\"started on"
                            + " the ticket\"}"),
                "MINE-1");

    assertThat(answered).isEqualTo("recorded for MINE-1");
  }

  @Test
  void notifiesTheHumanWithTheTitleAndLineTheCallerGave() {
    Notifications notifications = mock(Notifications.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new StatusTools(
            mock(AgentStatusReports.class),
            mock(MessageContexts.class),
            mock(OwnStatusReports.class),
            new CallerScope(mock(StateService.class)),
            notifications)
        .declare(registered);
    ToolHandler handler = registered.handlers().get("notify_user");

    String answered =
        Objects.requireNonNull(handler)
            .call(
                new JsonMapper().readTree("{\"title\":\"jagt\",\"message\":\"round addressed\"}"),
                "MINE-1");

    verify(notifications)
        .send(Notification.fromAgent(Point.YOUR_MOVE.id(), null, "jagt", "round addressed"));
    assertThat(answered).isEqualTo("Notification sent");
  }
}
