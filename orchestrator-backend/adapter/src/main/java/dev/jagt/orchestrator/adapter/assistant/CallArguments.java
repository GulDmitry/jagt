package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** The CLI arguments of a headless call that depend on its kind and its extras. */
final class CallArguments {

  private CallArguments() {}

  /** The call's own model flag where it names one, else the configured model. */
  static List<String> model(@Nullable String configured, Extras extras) {
    List<String> arguments = new ArrayList<>();
    if (!extras.flags().contains("--model") && configured != null && !configured.isBlank()) {
      arguments.addAll(List.of("--model", configured));
    }
    arguments.addAll(extras.flags());
    return arguments;
  }

  static List<String> permissions(AssistantCallKind kind, List<String> allowed) {
    List<String> arguments = new ArrayList<>(List.of("--permission-mode", "dontAsk"));
    List<String> refused = TrackerWriteFence.refusedFor(kind, ReadOnlyTools.MCP_WRITES);
    if (!refused.isEmpty()) {
      arguments.add("--disallowedTools");
      arguments.addAll(refused);
    }
    if (!allowed.isEmpty()) {
      arguments.add("--allowedTools");
      arguments.addAll(allowed);
    }
    return arguments;
  }
}
