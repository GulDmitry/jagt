package dev.jagt.orchestrator.surface.mcp.tools;

import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.debug.RecordTail;
import dev.jagt.orchestrator.protocol.debug.ScreenRead;
import dev.jagt.orchestrator.protocol.debug.TranscriptRead;
import dev.jagt.orchestrator.service.log.DebugReads;
import dev.jagt.orchestrator.service.log.ScreenReads;
import dev.jagt.orchestrator.surface.mcp.Audience;
import dev.jagt.orchestrator.surface.mcp.Effect;
import dev.jagt.orchestrator.surface.mcp.McpToolRegistry;
import dev.jagt.orchestrator.surface.mcp.McpTools;
import dev.jagt.orchestrator.surface.ui.log.LogReads;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DebugTools implements McpTools {

  private final LogReads logs;
  private final DebugReads reads;
  private final ScreenReads screens;

  @Override
  public void declare(McpToolRegistry tools) {
    tools.tool(
        "read_record",
        Audience.ROOT,
        Effect.REPORTS,
        RecordTail.SCHEMA,
        RecordTail.class,
        (_, _) -> MessageContext.NONE,
        (said, _) -> logs.read(said));

    tools.tool(
        "read_transcript",
        Audience.ROOT,
        Effect.REPORTS,
        TranscriptRead.SCHEMA,
        TranscriptRead.class,
        (_, _) -> MessageContext.NONE,
        (said, _) -> reads.transcript(said.taskId(), said.count()));

    tools.tool(
        "read_screen",
        Audience.ROOT,
        Effect.REPORTS,
        ScreenRead.SCHEMA,
        ScreenRead.class,
        (_, _) -> MessageContext.NONE,
        (said, _) -> screens.screen(said));
  }
}
