package dev.jagt.orchestrator.surface.mcp.tools;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.message.TaskRef;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.surface.mcp.Audience;
import dev.jagt.orchestrator.surface.mcp.Effect;
import dev.jagt.orchestrator.surface.mcp.McpToolRegistry;
import dev.jagt.orchestrator.surface.mcp.McpTools;
import dev.jagt.orchestrator.surface.mcp.refusal.CallerScope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RefreshTools implements McpTools {

  private final CommandService commands;
  private final CallerScope callerScope;

  @Override
  public void declare(McpToolRegistry tools) {
    tools.tool(
        "refresh_files",
        Audience.ANYONE,
        Effect.CHANGES,
        TaskRef.schema(
            "Copy the base's `worktree.copyGlobs` files into the task's worktrees again,"
                + " replacing them. Answers finished, or failed with its cause."),
        TaskRef.class,
        (said, caller) -> MessageContext.NONE,
        (said, caller) ->
            commands.execute(callerScope.resolve(said.taskId(), caller), TaskAction.REFRESH));
  }
}
