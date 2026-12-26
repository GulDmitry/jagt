package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.GitDistrust;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.Optional;
import lombok.With;

/**
 * Fact sources whose window reads a live agent and whose repository is trusted, until told
 * otherwise.
 */
@With
public record TestFactSourcesBuilder(AgentPresence agents, GitDistrust trust) {

  public static TestFactSourcesBuilder factSources() {
    return new TestFactSourcesBuilder(_ -> new Reading.Read<>(true), _ -> new Reading.Gone<>());
  }

  public FactSources build() {
    return new FactSources(
        agents,
        _ -> false,
        trust,
        _ -> false,
        () -> ActionOrigin.BOARD,
        _ -> Optional.empty(),
        _ -> Facts.Reach.defaults());
  }
}
