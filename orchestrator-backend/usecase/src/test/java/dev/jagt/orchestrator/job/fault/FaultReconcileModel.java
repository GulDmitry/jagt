package dev.jagt.orchestrator.job.fault;

import static dev.jagt.orchestrator.job.TestStuckLogBuilder.stuckLog;
import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.job.usage.TestRateLimitEndingBuilder.rateLimitEnding;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.job.deploy.DeployPress;
import dev.jagt.orchestrator.job.reconcile.DeployEffect;
import dev.jagt.orchestrator.job.reconcile.ReconcileJob;
import dev.jagt.orchestrator.job.reconcile.StepClocks;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import java.nio.file.Path;
import java.util.List;

final class FaultReconcileModel {

  private final Path root;
  private final FaultSceneModel scene;
  private final FaultPortsModel ports;

  FaultReconcileModel(Path root, FaultSceneModel scene, FaultPortsModel ports) {
    this.root = root;
    this.scene = scene;
    this.ports = ports;
  }

  ReconcileJob build(
      StateService state, ConfigService config, TaskStops stops, Reconciliations reconciliations) {
    var clock = scene.clock();
    return new ReconcileJob(
        reconciliations,
        new StepClocks(OrchestratorProperties.defaults(), config, ports.getReach()),
        config,
        ports.getNewToShip(),
        reconcileEffects(state)
            .build(
                List.of(
                    new DeployEffect(
                        ports.getCodeHost(),
                        state,
                        clock,
                        new DeployPress(config, ports.getCommands(), state))),
                stops,
                rateLimitEnding(state).build(),
                stuckLog(root).build()));
  }
}
