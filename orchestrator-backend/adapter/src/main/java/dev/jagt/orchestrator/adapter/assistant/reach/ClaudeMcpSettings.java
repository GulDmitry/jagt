package dev.jagt.orchestrator.adapter.assistant.reach;

import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.AssistantProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What the probe reads of the install's settings: the CLI, its disabled plugins, a pinned set. */
@Component
@RequiredArgsConstructor
class ClaudeMcpSettings {

  private final ClaudeProperties claude;
  private final AssistantProperties assistant;

  String command() {
    return claude.command();
  }

  boolean disables(String serverName) {
    return claude.disablesServer(serverName);
  }

  boolean pinsServers() {
    return !assistant.mcpConfig().isBlank();
  }

  /** The command that has a read declare its servers, each carrying its own login. */
  String declaringFix() {
    return claude.command()
        + " --strict-mcp-config --mcp-config "
        + assistant.mcpConfig()
        + " --setting-sources "
        + assistant.settingSources()
        + ", then /mcp: a declared server carries its own login";
  }
}
