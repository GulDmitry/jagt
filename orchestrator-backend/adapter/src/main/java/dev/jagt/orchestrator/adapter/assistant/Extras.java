package dev.jagt.orchestrator.adapter.assistant;

import java.util.List;

/**
 * What one headless call adds to its kind's own: {@code tools} allowed beside the server's reads,
 * and {@code flags} appended to the CLI's arguments.
 */
record Extras(List<String> tools, List<String> flags) {

  static final Extras NONE = new Extras(List.of(), List.of());

  Extras {
    tools = List.copyOf(tools);
    flags = List.copyOf(flags);
  }
}
