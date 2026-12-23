package dev.jagt.orchestrator.surface.mcp.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.message.Message;
import dev.jagt.orchestrator.service.log.DebugReads;
import dev.jagt.orchestrator.service.log.ScreenReads;
import dev.jagt.orchestrator.surface.mcp.Audience;
import dev.jagt.orchestrator.surface.mcp.Effect;
import dev.jagt.orchestrator.surface.mcp.McpToolRegistry;
import dev.jagt.orchestrator.surface.mcp.MessageHandler;
import dev.jagt.orchestrator.surface.ui.log.LogReads;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DebugToolsTest {

  @ParameterizedTest
  @CsvSource({"read_record", "read_transcript", "read_screen"})
  void declaresEachDebugReadAsTheRootsAndAsChangingNothing(String tool) {
    Registered registered = new Registered();

    new DebugTools(mock(LogReads.class), mock(DebugReads.class), mock(ScreenReads.class))
        .declare(registered);

    assertThat(registered.tools).containsEntry(tool, "ROOT REPORTS");
  }

  private static final class Registered implements McpToolRegistry {

    private final Map<String, String> tools = new HashMap<>();

    @Override
    public <T extends Message> void tool(
        String name,
        Audience audience,
        Effect effect,
        Function<@Nullable String, Schema> schema,
        Class<T> message,
        BiFunction<T, @Nullable String, MessageContext> context,
        MessageHandler<T> handler) {
      tools.put(name, audience + " " + effect);
    }
  }
}
