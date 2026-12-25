package dev.jagt.orchestrator.surface.mcp.tools;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.message.SessionStart;
import dev.jagt.orchestrator.protocol.message.TaskInstructions;
import dev.jagt.orchestrator.protocol.message.TaskRef;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.surface.mcp.Audience;
import dev.jagt.orchestrator.surface.mcp.Effect;
import dev.jagt.orchestrator.surface.mcp.McpToolRegistry;
import dev.jagt.orchestrator.surface.mcp.McpTools;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SessionTools implements McpTools {

  private final AgentSessions sessions;
  private final SessionRelay relay;
  private final CommandService commands;

  @Override
  public void declare(McpToolRegistry tools) {
    tools.tool(
        "open_task_tab",
        Audience.ROOT,
        Effect.CHANGES,
        SessionStart.SCHEMA,
        SessionStart.class,
        (_, _) -> MessageContext.NONE,
        (said, _) -> sessions.openTaskTab(said.taskId(), said.mode()));

    tools.tool(
        "close_task_tab",
        Audience.ROOT,
        Effect.CHANGES,
        TaskRef.schema(
            "Close a task's tab and kill its agent session (e.g. when the task is finished)."
                + " Worktree and state entry are kept: only the human's done retires a task."),
        TaskRef.class,
        (_, _) -> MessageContext.NONE,
        (said, _) -> sessions.closeTaskTab(said.taskId()));

    tools.tool(
        "focus_task",
        Audience.ROOT,
        Effect.CHANGES,
        TaskRef.schema(
            "Bring the task's agent window to the user's screen: select its tab and raise the"
                + " viewer. A running session is kept; one that is down is re-entered, keeping what"
                + " it knew where it can. Returns what the human still has to do to see it."),
        TaskRef.class,
        (_, _) -> MessageContext.NONE,
        (said, _) -> commands.execute(said.taskId(), TaskAction.FOCUS));

    tools.tool(
        "write_task_context",
        Audience.ROOT,
        Effect.CHANGES,
        TaskInstructions.SCHEMA,
        TaskInstructions.class,
        (_, _) -> MessageContext.NONE,
        (said, _) -> relay.writeTaskContext(said.taskId(), said.instructions()));
  }
}
