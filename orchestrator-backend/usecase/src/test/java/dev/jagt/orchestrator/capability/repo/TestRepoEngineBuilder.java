package dev.jagt.orchestrator.capability.repo;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FactSources;
import dev.jagt.orchestrator.flow.FlowEngine;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Capabilities;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.testing.FakeClock;
import java.util.List;
import java.util.Optional;

public record TestRepoEngineBuilder() {

  public static TestRepoEngineBuilder repoEngine() {
    return new TestRepoEngineBuilder();
  }

  public FlowEngine build(StateService state, TaskCapability capability, AgentPresence presence) {
    return new FlowEngine(
        state,
        new Capabilities(List.of(capability), List.of()),
        new FactSources(
            presence,
            _ -> false,
            _ -> new Reading.Gone<>(),
            _ -> false,
            () -> ActionOrigin.BOARD,
            _ -> Optional.empty(),
            _ -> Facts.Reach.defaults()),
        new FakeClock(),
        new FlowRules(new TaskChart(Composition.builtIn())));
  }
}
