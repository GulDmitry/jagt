package dev.jagt.orchestrator.adapter.agent.hook;

import dev.jagt.orchestrator.adapter.agent.McpEndpoint;
import dev.jagt.orchestrator.port.agent.Sandbox;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** The files Claude reads from a worktree: its MCP config and its settings, built as one tree. */
public final class ClaudeSettingsJson {

  public static final JsonMapper JSON = new JsonMapper();

  /**
   * Every turn rereads the whole context, so a task session left to grow to its 1M window pays for
   * it each time.
   */
  public static final int COMPACT_AT_TOKENS = 300_000;

  private ClaudeSettingsJson() {}

  /**
   * Written per worktree rather than symlinked from the root, because the header value IS the
   * worktree path.
   */
  public static String mcpJson(String url, String worktreePath) {
    ObjectNode root = JSON.createObjectNode();
    ObjectNode jagt = root.withObjectProperty("mcpServers").withObjectProperty("jagt-orchestrator");
    jagt.put("type", "http");
    jagt.put("url", url);
    jagt.withObjectProperty("headers").put(McpEndpoint.CALLER_HEADER, worktreePath);
    return pretty(root);
  }

  /**
   * Without {@code enableAllProjectMcpServers} a spawned session stops at a "New MCP server found"
   * prompt, and without the allow-list the permission classifier gates individual calls — prompts
   * nobody answers. A worktree is an untrusted project, where the human's global output style may
   * not apply; disabling plugins keeps a ~1-2GB language server from spawning per worktree.
   */
  public static String settingsJson(
      @Nullable String outputStyle,
      List<String> disabledPlugins,
      List<String> allowedTools,
      ObjectNode... sections) {
    ObjectNode root = JSON.createObjectNode();
    if (outputStyle != null && !outputStyle.isBlank()) {
      root.put("outputStyle", outputStyle);
    }
    if (disabledPlugins != null) {
      ObjectNode plugins = JSON.createObjectNode();
      disabledPlugins.stream()
          .filter(p -> p != null && !p.isBlank())
          .forEach(p -> plugins.put(p.strip(), false));
      if (!plugins.isEmpty()) {
        root.set("enabledPlugins", plugins);
      }
    }
    for (ObjectNode section : sections) {
      root.setAll(section);
    }
    root.withObjectProperty("env")
        .put("CLAUDE_CODE_AUTO_COMPACT_WINDOW", String.valueOf(COMPACT_AT_TOKENS));
    root.put("enableAllProjectMcpServers", true);
    root.put("autoMemoryEnabled", false);
    root.put("idleCompaction", false);
    ObjectNode permissions = root.withObjectProperty("permissions");
    ArrayNode allow = permissions.withArrayProperty("allow");
    Stream.concat(
            Stream.of("mcp__jagt-orchestrator", "Bash(git:*)"),
            allowedTools == null ? Stream.empty() : allowedTools.stream())
        .filter(tool -> tool != null && !tool.isBlank())
        .forEach(tool -> allow.add(tool.strip()));
    permissions.withArrayProperty("deny").add("AskUserQuestion");
    return pretty(root);
  }

  public static ObjectNode claudeMdExcludesJson(List<Path> ruleFiles) {
    ObjectNode root = JSON.createObjectNode();
    if (!ruleFiles.isEmpty()) {
      ArrayNode excludes = root.withArrayProperty("claudeMdExcludes");
      ruleFiles.forEach(file -> excludes.add(file.toString()));
    }
    return root;
  }

  /**
   * The sandbox binds the shell alone; Claude's edit tools ask outside the working directory
   * without a rule.
   */
  public static Stream<String> editRules(Sandbox sandbox) {
    return sandbox.writable().stream().map(path -> "Edit(/" + path.toAbsolutePath() + "/**)");
  }

  /**
   * Claude's sandbox reaches the network through a web proxy alone, which lets through the hosts
   * the sandbox names, every host by default; a socket and a local port stay open for a container
   * client and a tunnel, the OS trust store for a TLS client.
   */
  public static ObjectNode sandboxJson(Sandbox sandbox) {
    ObjectNode root = JSON.createObjectNode();
    if (!sandbox.enabled()) {
      return root;
    }
    ObjectNode block = root.withObjectProperty("sandbox");
    block.put("enabled", true);
    block.put("failIfUnavailable", true);
    block.put("autoAllowBashIfSandboxed", true);
    block.put("allowUnsandboxedCommands", sandbox.outsideAllowed());
    block.put("enableWeakerNetworkIsolation", sandbox.weakNetwork());
    block.set("excludedCommands", JSON.valueToTree(sandbox.excludedCommands()));
    block
        .withObjectProperty("filesystem")
        .set(
            "allowWrite",
            JSON.valueToTree(sandbox.writable().stream().map(Path::toString).toList()));
    ObjectNode network = block.withObjectProperty("network");
    ArrayNode domains = network.putArray("allowedDomains");
    sandbox.allowedDomains().forEach(domains::add);
    network.put("allowLocalBinding", true);
    network.put("allowAllUnixSockets", true);
    return root;
  }

  public static String pretty(ObjectNode root) {
    return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(root);
  }
}
