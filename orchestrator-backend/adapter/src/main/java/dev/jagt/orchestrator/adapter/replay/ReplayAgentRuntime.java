package dev.jagt.orchestrator.adapter.replay;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * A session that is a recorded run played back: its window idles, its moves come from {@link
 * ReplaySessions}.
 */
@Component
@ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "replay")
public class ReplayAgentRuntime implements AgentRuntime {

  @Override
  public String cli() {
    return "replay";
  }

  @Override
  public String displayName() {
    return "Replay";
  }
}
