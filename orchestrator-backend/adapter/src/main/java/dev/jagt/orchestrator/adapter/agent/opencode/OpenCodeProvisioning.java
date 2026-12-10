package dev.jagt.orchestrator.adapter.agent.opencode;

import static dev.jagt.orchestrator.adapter.agent.WorktreeWiring.write;

import dev.jagt.orchestrator.adapter.agent.McpEndpoint;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** The config an OpenCode session reads: jagt as a remote server, every tool allowed. */
@RequiredArgsConstructor
final class OpenCodeProvisioning implements AgentProvisioning {

  static final String CONFIG_FILE = ".jagt/opencode/opencode.json";

  private static final JsonMapper JSON = new JsonMapper();

  private final OpenCodeProperties opencode;
  private final McpEndpoint mcp;

  @Override
  public void provisionWorktree(AgentWorktree worktree) {
    ObjectNode root = JSON.createObjectNode();
    root.put("$schema", "https://opencode.ai/config.json");
    root.put("autoupdate", false);
    root.put("share", "disabled");
    ObjectNode permission = root.putObject("permission");
    permission.put("edit", "allow");
    permission.put("bash", "allow");
    permission.put("webfetch", "allow");
    ObjectNode server = root.putObject("mcp").putObject("jagt-orchestrator");
    server.put("type", "remote");
    server.put("url", mcp.url());
    server
        .putObject("headers")
        .put(McpEndpoint.CALLER_HEADER, McpEndpoint.callerHeaderValue(worktree.path()));
    server.put("oauth", false);
    server.put("enabled", true);
    OpenCodeProvider.write(root, opencode);
    write(
        worktree.path().resolve(CONFIG_FILE),
        JSON.writerWithDefaultPrettyPrinter().writeValueAsString(root));
  }
}
