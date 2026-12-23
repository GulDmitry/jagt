package dev.jagt.orchestrator.startup;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import java.util.List;

public record TestClaudeLikeRuntimeBuilder() {

  public static TestClaudeLikeRuntimeBuilder claudeLikeRuntime() {
    return new TestClaudeLikeRuntimeBuilder();
  }

  public AgentRuntime build() {
    return new ClaudeLike();
  }

  private static final class ClaudeLike implements AgentRuntime {

    @Override
    public String displayName() {
      return "claude-like";
    }

    @Override
    public String cli() {
      return "claude";
    }

    @Override
    public List<String> models() {
      return List.of("opus", "sonnet");
    }

    @Override
    public List<String> efforts() {
      return List.of("medium", "high");
    }
  }
}
