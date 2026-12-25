package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.config.declared.EndpointProperties;
import java.nio.file.Path;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Where an agent's MCP client reaches jagt, and how it says WHICH task it is. A client supporting a
 * remote server carries {@link #CALLER_HEADER} itself; one that can only SPAWN a server gets the
 * bridge, which POSTs the same header. The endpoint can be static because the header, not the
 * address, carries the worktree.
 */
@Component
public class McpEndpoint {

  /** Identity, never a secret: which task an MCP call comes from. */
  public static final String CALLER_HEADER = "X-Working-Directory";

  private final String url;

  // Unset, derived from the running port, so moving the backend cannot point every agent at a dead
  // one.
  public McpEndpoint(EndpointProperties endpoints, @Value("${server.port}") int port) {
    url = Objects.requireNonNullElse(endpoints.mcpUrl(), "http://127.0.0.1:" + port + "/mcp");
  }

  public String url() {
    return url;
  }

  public static String callerHeaderValue(Path worktree) {
    return worktree.toAbsolutePath().normalize().toString();
  }
}
