package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.Rung;
import java.util.List;

/** Claude's identity: its name and the models a session may ask for. */
public class ClaudeAgentRuntime implements AgentRuntime {

  private static final List<String> MODELS = List.of("fable", "opus", "sonnet", "haiku");
  private static final List<String> EFFORTS = List.of("low", "medium", "high", "xhigh", "max");
  private static final List<Rung> TIERS =
      List.of(
          new Rung("claude", "sonnet", "medium"),
          new Rung("claude", "sonnet", "high"),
          new Rung("claude", "opus", "high"));

  @Override
  public String displayName() {
    return "Claude";
  }

  @Override
  public List<String> models() {
    return MODELS;
  }

  @Override
  public String cli() {
    return "claude";
  }

  @Override
  public List<String> efforts() {
    return EFFORTS;
  }

  @Override
  public List<Rung> tiers() {
    return TIERS;
  }
}
