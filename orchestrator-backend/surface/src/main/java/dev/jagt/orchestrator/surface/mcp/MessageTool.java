package dev.jagt.orchestrator.surface.mcp;

import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.protocol.message.Message;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.surface.mcp.refusal.ToolFailure;
import dev.jagt.orchestrator.surface.mcp.refusal.ToolRefusal;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Admitting the caller, reading a tool's arguments as a message, judging it, and only then running
 * it — in ONE place, so that a tool cannot be the one that skipped a step and a test cannot
 * exercise a path the server does not take.
 */
public final class MessageTool {

  private MessageTool() {}

  public static <T extends Message> ToolHandler of(
      ObjectMapper mapper,
      String name,
      Audience audience,
      Class<T> message,
      BiFunction<T, @Nullable String, MessageContext> context,
      MessageHandler<T> handler) {
    return (given, callerTaskId) -> {
      T said = admitted(mapper, name, audience, message, context, given, callerTaskId);
      return OriginContext.because(said.why(), () -> handler.call(said, callerTaskId));
    };
  }

  private static <T extends Message> T admitted(
      ObjectMapper mapper,
      String name,
      Audience audience,
      Class<T> message,
      BiFunction<T, @Nullable String, MessageContext> context,
      JsonNode given,
      @Nullable String callerTaskId) {
    JsonNode args = given.isMissingNode() || given.isNull() ? mapper.createObjectNode() : given;
    if (!audience.admits(callerTaskId)) {
      throw new ToolRefusal(
          ToolFailure.PERMISSION,
          name + " is root-only: a sub-agent may only act" + " inside its own worktree");
    }
    T said;
    try {
      said = mapper.treeToValue(args, message);
    } catch (JacksonException unreadable) {
      String reason = name + " has unreadable arguments: " + unreadable.getOriginalMessage();
      throw new ToolRefusal(ToolFailure.VALIDATION, reason, unreadable);
    }
    List<Violation> violations = new ArrayList<>(misspelled(args, message));
    violations.addAll(said.violations(context.apply(said, callerTaskId)));
    if (!violations.isEmpty()) {
      throw new ToolRefusal(ToolFailure.VALIDATION, Message.refusal(violations));
    }
    return said;
  }

  /**
   * A misspelling of a field the call left out would otherwise run the call on that field's
   * default.
   */
  private static List<Violation> misspelled(JsonNode args, Class<? extends Message> message) {
    Map<String, String> declared =
        Arrays.stream(message.getRecordComponents())
            .collect(
                Collectors.toMap(
                    component -> folded(component.getName()), RecordComponent::getName));
    return args.properties().stream()
        .map(Map.Entry::getKey)
        .filter(name -> declared.containsKey(folded(name)) && !args.has(declared.get(folded(name))))
        .map(name ->
            new Violation(name, "not a field; did you mean " + declared.get(folded(name)) + "?"))
        .toList();
  }

  private static String folded(String name) {
    return name.replaceAll("[_-]", "").toLowerCase(Locale.ROOT);
  }
}
