package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.capability.ApprovePostCapability;
import dev.jagt.orchestrator.capability.ShelveCapability;
import dev.jagt.orchestrator.capability.deploy.DeployCapability;
import dev.jagt.orchestrator.capability.done.DoneCapability;
import dev.jagt.orchestrator.capability.ship.ShipCapability;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FactSources;
import dev.jagt.orchestrator.flow.FlowEngine;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Capabilities;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.testing.FakeAgentPresence;
import java.util.List;
import java.util.Optional;

final class FaultEngineModel {

  private final FaultSceneModel scene;
  private final FaultPortsModel ports;

  FaultEngineModel(FaultSceneModel scene, FaultPortsModel ports) {
    this.scene = scene;
    this.ports = ports;
  }

  FlowEngine build(StateService state) {
    return new FlowEngine(
        state,
        new Capabilities(
            List.of(
                new ShipCapability(ports.getCapabilities().getShips()),
                new DeployCapability(ports.getCapabilities().getDeploys()),
                new ApprovePostCapability(state),
                new ShelveCapability(state),
                new DoneCapability(
                    ports.getCapabilities().getRetirement(),
                    ports.getCapabilities().getFinished(),
                    ports.getCapabilities().getArtifacts(),
                    ports.getCapabilities().getFolders())),
            List.of()),
        new FactSources(
            new FakeAgentPresence(),
            _ -> false,
            _ -> Optional.empty(),
            _ -> false,
            () -> ActionOrigin.BOARD,
            _ -> Optional.empty(),
            _ -> Facts.Reach.defaults()),
        scene.clock(),
        new FlowRules(new TaskChart(Composition.builtIn())));
  }
}
