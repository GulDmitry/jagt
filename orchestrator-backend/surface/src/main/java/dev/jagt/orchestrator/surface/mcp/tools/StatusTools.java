package dev.jagt.orchestrator.surface.mcp.tools;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.message.UserNotice;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.report.MessageContexts;
import dev.jagt.orchestrator.service.report.OwnStatusReports;
import dev.jagt.orchestrator.surface.mcp.Audience;
import dev.jagt.orchestrator.surface.mcp.Effect;
import dev.jagt.orchestrator.surface.mcp.McpToolRegistry;
import dev.jagt.orchestrator.surface.mcp.McpTools;
import dev.jagt.orchestrator.surface.mcp.refusal.CallerScope;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StatusTools implements McpTools {

  private final AgentStatusReports statusReports;
  private final MessageContexts contexts;
  private final OwnStatusReports ownReports;
  private final CallerScope callerScope;
  private final Notifications notifications;

  /**
   * The task a report is about: the one it names where a Master sent it, else the caller's own
   * worktree.
   */
  private String taskOf(AgentStatusMessage said, @Nullable String caller) {
    return callerScope.resolve(said.taskId(), caller);
  }

  private Schema schemaFor(@Nullable String caller) {
    return AgentStatusMessage.schemaFor(caller == null ? Map.of() : ownReports.allowed(caller));
  }

  @Override
  public void declare(McpToolRegistry tools) {
    tools.tool(
        "update_agent_status",
        Audience.ANYONE,
        Effect.REPORTS,
        this::schemaFor,
        AgentStatusMessage.class,
        (said, caller) ->
            caller == null
                ? contexts.contextFor(taskOf(said, caller))
                : ownReports.contextFor(said, taskOf(said, caller)),
        (said, caller) ->
            caller == null
                ? statusReports.report(said, taskOf(said, caller))
                : ownReports.report(said, taskOf(said, caller)));

    tools.tool(
        "notify_user",
        Audience.ANYONE,
        Effect.REPORTS,
        UserNotice.SCHEMA,
        UserNotice.class,
        (_, _) -> MessageContext.NONE,
        (said, _) -> {
          notifications.send(
              Notification.fromAgent(Point.YOUR_MOVE.id(), null, said.title(), said.message()));
          return "Notification sent";
        });
  }
}
