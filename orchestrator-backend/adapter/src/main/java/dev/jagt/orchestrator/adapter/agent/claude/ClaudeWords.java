package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.adapter.agent.SessionTexts;
import dev.jagt.orchestrator.adapter.agent.hook.ClaudeSettingsJson;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import java.util.Set;

/** What Claude says and answers in its own words. */
final class ClaudeWords implements AgentWords {

  @Override
  public String compactedStart() {
    return SessionTexts.compactedStart("claude");
  }

  @Override
  public String rateLimitError() {
    return SessionTexts.rateLimitError("claude");
  }

  @Override
  public Set<String> continuingEnds() {
    return SessionTexts.continuingEnds("claude");
  }

  @Override
  public String refusedTurnEnd(String reason) {
    return ClaudeSettingsJson.JSON
        .createObjectNode()
        .put("decision", "block")
        .put("reason", reason)
        .toString();
  }

  @Override
  public String blockedPrompt(String reason) {
    return refusedTurnEnd(reason);
  }

  @Override
  public String toldTheHuman(String line) {
    return ClaudeSettingsJson.JSON.createObjectNode().put("systemMessage", line).toString();
  }
}
