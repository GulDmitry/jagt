package dev.jagt.orchestrator.adapter.assistant;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** The MCP tools a headless read may call: a server by its read-shaped tools, never in full. */
final class McpReads {

  /**
   * An allow glob needs the literal server before it, so a read is allowed by its verb, server by
   * server. {@code query} is none: a database server's query runs SQL.
   */
  private static final List<String> READ_VERBS =
      List.of(
          "get",
          "list",
          "search",
          "read",
          "fetch",
          "find",
          "describe",
          "lookup",
          "whoami",
          "discover");

  /** A read named by what it returns, not by a verb. */
  private static final List<String> READ_NOUNS = List.of("discussions", "notes");

  private static final Pattern BARE_SERVER = Pattern.compile("mcp__(?!.*__)[^*]+");

  private McpReads() {}

  /**
   * A bare server the human names is its reads; only a tool or a glob named in full widens past
   * them.
   */
  static List<String> named(List<String> tools) {
    return tools.stream()
        .flatMap(tool -> BARE_SERVER.matcher(tool).matches() ? readsOf(tool) : Stream.of(tool))
        .toList();
  }

  /** The MCP tools among the human's allowed ones, a bare server as its reads. */
  static List<String> mcpNamed(List<String> allowed) {
    return named(allowed.stream().filter(tool -> tool.startsWith("mcp__")).toList());
  }

  static Stream<String> readsOf(String server) {
    return Stream.concat(
        READ_VERBS.stream().map(verb -> server + "__" + verb + "*"),
        READ_NOUNS.stream().map(noun -> server + "__*" + noun + "*"));
  }
}
