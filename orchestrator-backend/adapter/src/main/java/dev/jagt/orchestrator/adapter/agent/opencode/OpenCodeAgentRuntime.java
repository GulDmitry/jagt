package dev.jagt.orchestrator.adapter.agent.opencode;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.service.ConfigService;
import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;

/**
 * OpenCode reads {@code AGENTS.md} natively and reaches jagt as a remote MCP server carrying the
 * caller header; it has no sandbox.
 */
@RequiredArgsConstructor
public class OpenCodeAgentRuntime implements AgentRuntime, StartupCheck {

  private static final String CLI_KEY = "orchestrator.agent.cli";

  private final Supplier<ConfigService> config;

  @Override
  public List<Problem> problems() {
    if (config.get().load().agent().sandboxOrDefault().enabledOrDefault()) {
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
  public String cli() {
    return "opencode";
  }

  @Override
  public String displayName() {
    return "OpenCode";
  }
}
