package dev.jagt.orchestrator.adapter.agent.codex;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Codex reads {@code AGENTS.md} natively, so there is no alias to create; it reaches jagt through a
 * stdio bridge, which is why it needs Node.
 */
@Component
@ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "codex")
@RequiredArgsConstructor
public class CodexAgentRuntime implements AgentRuntime, StartupCheck {

  private final OrchestratorPaths paths;

  @Override
  public List<Problem> problems() {
    List<Problem> problems = new ArrayList<>();
    Path bridge = paths.root().resolve("mcp_client.js");
    if (!Files.isRegularFile(bridge)) {
      problems.add(
          new Problem(
              "orchestrator.agent.cli",
              "orchestrator.agent.cli=codex needs "
                  + bridge
                  + ", which is not there — the agent reaches jagt through it."));
    }
    if (!Executables.onPath("node")) {
      problems.add(
          new Problem(
              "node",
              "orchestrator.agent.cli=codex needs node on PATH — it spawns the bridge itself."));
    }
    return problems;
  }

  @Override
  public String displayName() {
    return "Codex";
  }
}
