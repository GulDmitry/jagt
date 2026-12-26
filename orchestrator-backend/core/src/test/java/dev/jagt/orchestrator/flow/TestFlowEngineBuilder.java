package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Capabilities;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import lombok.With;

/** An engine reading no outside fact, whose clock stands still. */
@With
public record TestFlowEngineBuilder(String finding, boolean approvalRequired) {

  public static TestFlowEngineBuilder engine() {
    return new TestFlowEngineBuilder("", false);
  }

  public FlowEngine build(ReducingStore tasks, AgentPresence agents, Capabilities capabilities) {
    return new FlowEngine(
        tasks,
        capabilities,
        new FactSources(
            agents,
            _ -> false,
            _ -> new Reading.Gone<>(),
            _ -> false,
            () -> ActionOrigin.BOARD,
            _ -> Optional.of(finding).filter(text -> !text.isEmpty()),
            _ -> Facts.Reach.defaults().withRequireApproval(approvalRequired)),
        Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
        new FlowRules(new TaskChart(Composition.builtIn())));
  }
}
