package dev.jagt.orchestrator.eval;

import java.util.Map;
import java.util.stream.Collectors;

/** One call an eval's subject made: a tool or an HTTP method, and what it was given. */
public record HeardCall(String name, String argument) {

  /** A tool call, its input values joined in the order the tool received them. */
  public static HeardCall ofTool(String tool, Map<String, Object> input) {
    return new HeardCall(
        tool, input.values().stream().map(String::valueOf).collect(Collectors.joining(" ")));
  }
}
