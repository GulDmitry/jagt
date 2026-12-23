package dev.jagt.orchestrator.surface.mcp;

import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.message.Message;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * Where a tool says it exists. There is one way to declare one and its arguments ARE a protocol
 * message: the schema comes off the message, the arguments are read into it, and it is judged
 * before the handler sees it. A tool that skips validation is not something to test for — it does
 * not compile.
 */
@FunctionalInterface
public interface McpToolRegistry {

  /**
   * {@code context} answers what the message's rules need to know about the world; {@code schema}
   * renders the form for the caller's task id, null for the Master. A {@link Schema} is itself the
   * form every caller is given alike.
   */
  <T extends Message> void tool(
      String name,
      Audience audience,
      Effect effect,
      Function<@Nullable String, Schema> schema,
      Class<T> message,
      BiFunction<T, @Nullable String, MessageContext> context,
      MessageHandler<T> handler);
}
