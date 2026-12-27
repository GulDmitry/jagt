package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.adapter.agent.HookEndpoint;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.service.gate.ReadScopes;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * A headless read takes its orders from the text it reads, so what it may call is bounded here, not
 * in the prompt.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class ReadOnlyTools {

  /**
   * Behind the fence, a second line: a write the human allowed everywhere is denied by its verb.
   */
  static final List<String> MCP_WRITES =
      Stream.concat(
              Stream.of(
                      "accept",
                      "add",
                      "approve",
                      "archive",
                      "assign",
                      "cancel",
                      "click",
                      "close",
                      "comment",
                      "create",
                      "delete",
                      "drag",
                      "edit",
                      "emulate",
                      "evaluate",
                      "exec",
                      "fill",
                      "fork",
                      "handle",
                      "hover",
                      "insert",
                      "invite",
                      "lighthouse",
                      "link",
                      "manage",
                      "mark",
                      "merge",
                      "move",
                      "navigate",
                      "new",
                      "patch",
                      "performance",
                      "post",
                      "press",
                      "publish",
                      "push",
                      "put",
                      "python",
                      "react",
                      "remove",
                      "rename",
                      "replace",
                      "reply",
                      "resolve",
                      "respond",
                      "run",
                      "save",
                      "schedule",
                      "select",
                      "send",
                      "set",
                      "share",
                      "start",
                      "stop",
                      "submit",
                      "take",
                      "transition",
                      "trigger",
                      "type",
                      "update",
                      "upload",
                      "wait",
                      "write")
                  .map(verb -> "mcp__*__" + verb + "*"),
              // A read's own name may hold `merge` or `type`, so only these verbs are refused
              // mid-name.
              Stream.of(
                      "audit", "clear", "create", "delete", "remove", "rename", "replace", "send",
                      "start", "submit", "update", "upload", "write")
                  .flatMap(verb ->
                      Stream.of(
                          "mcp__*__*_" + verb,
                          "mcp__*__*_" + verb + "_*",
                          "mcp__*__*-" + verb + "*",
                          "mcp__*__*"
                              + Character.toUpperCase(verb.charAt(0))
                              + verb.substring(1)
                              + "*")))
          .toList();

  private final McpHealth mcp;
  private final AssistantProperties assistant;
  private final ReadScopes scopes;
  private final HookEndpoint hooks;
  private final JsonMapper mapper = new JsonMapper();

  /**
   * Every call of the run under {@code fence} is put to jagt first: a hook's deny beats any allow
   * rule; a run of a kind told to answer now does so on the call reaching its count.
   */
  List<String> fence(String fence, ReadScope scope, AssistantCallKind kind) {
    scopes.open(fence, scope.withWrites(TrackerWriteFence.refusedFor(kind, MCP_WRITES)));
    kind.answerNowAfterCalls().ifPresent(calls -> scopes.answerNowAfter(fence, calls));
    return List.of(
        "--settings",
        mapper.writeValueAsString(
            Map.of(
                "disableAllHooks",
                false,
                "hooks",
                Map.of(
                    "PreToolUse",
                    hookOf(hooks.readGateCommand(fence)),
                    "PostToolUse",
                    hookOf(hooks.readResultCommand(fence))))));
  }

  private static List<Map<String, Object>> hookOf(String command) {
    return List.of(
        Map.of("hooks", List.of(Map.of("type", "command", "command", command, "timeout", 10))));
  }

  /** Size of the tool results the run under {@code fence} received, asked before {@link #lift}. */
  int resultChars(String fence) {
    return new ResultSizes(hooks.resultFile(fence)).total();
  }

  void open(String fence, ReadScope scope) {
    scopes.open(fence, scope.withWrites(MCP_WRITES));
  }

  /** Every call the run under {@code fence} made, asked before {@link #lift} forgets them. */
  List<String> calls(String fence) {
    return scopes.heard(fence);
  }

  /** How many calls the fence refused, asked before {@link #lift} forgets them. */
  int refusals(String fence) {
    return scopes.refusals(fence);
  }

  /**
   * Why the fence held nothing, where no call ever reached it: a managed policy may drop a hook
   * unsaid.
   */
  Optional<String> lift(String fence) {
    new ResultSizes(hooks.resultFile(fence)).discard();
    return scopes.close(fence) ? Optional.empty() : Optional.of("no call reached the read gate");
  }

  /**
   * The read-shaped tools of every server this kind of call loads, and the human's own list beside
   * them; a custom job's and a channel delivery's call is allowed only the tools its own entry
   * lists.
   */
  List<String> allowed(AssistantCallKind kind) {
    if (kind == AssistantCallKind.CUSTOM_JOB || kind == AssistantCallKind.CHANNEL_DELIVERY) {
      return List.of();
    }
    String pinned = assistant.mcpConfigFor(kind);
    List<String> servers = pinned.isBlank() ? listed() : declared(pinned);
    return Stream.concat(
            servers.stream()
                .map(name -> "mcp__" + name.replaceAll("[^A-Za-z0-9_-]", "_"))
                .flatMap(McpReads::readsOf),
            McpReads.named(assistant.allowedTools()).stream())
        .toList();
  }

  private List<String> listed() {
    Reading<List<String>> servers = mcp.servers();
    if (servers instanceof Reading.Read<List<String>>(List<String> names)) {
      return names;
    }
    log.atWarn()
        .setMessage("mcp servers unreadable")
        .addKeyValue("cause", servers.words())
        .addKeyValue("effect", "no mcp tool allowed")
        .log();
    return List.of();
  }

  private List<String> declared(String pinned) {
    try {
      String json = pinned.strip().startsWith("{") ? pinned : Files.readString(Path.of(pinned));
      return List.copyOf(mapper.readTree(json).path("mcpServers").propertyNames());
    } catch (IOException | InvalidPathException | JacksonException e) {
      log.atWarn()
          .setMessage("mcp config unreadable")
          .addKeyValue("path", pinned)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "no mcp tool allowed")
          .log();
      return List.of();
    }
  }
}
