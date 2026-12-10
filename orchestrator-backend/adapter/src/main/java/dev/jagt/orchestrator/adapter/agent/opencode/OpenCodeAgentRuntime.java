package dev.jagt.orchestrator.adapter.agent.opencode;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.service.ConfigService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * OpenCode reads {@code AGENTS.md} natively and reaches jagt as a remote MCP server carrying the
 * caller header; it has no sandbox.
 */
@Component
@ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "opencode")
@RequiredArgsConstructor
public class OpenCodeAgentRuntime implements AgentRuntime, StartupCheck {

  private static final String CLI_KEY = "orchestrator.agent.cli";

  private final ConfigService config;

  @Override
  public List<Problem> problems() {
    if (config.load().agent().sandboxOrDefault().enabledOrDefault()) {
      return List.of(
          new Problem(
              CLI_KEY,
              CLI_KEY
                  + "=opencode has no sandbox: set"
                  + " orchestrator.agent.sandbox.enabled: false."));
    }
    return List.of();
  }

  @Override
  public String displayName() {
    return "OpenCode";
  }
}
