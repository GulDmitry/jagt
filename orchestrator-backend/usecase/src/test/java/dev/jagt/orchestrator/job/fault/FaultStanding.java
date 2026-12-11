package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;

final class FaultStanding {

  private final FaultServices services;
  private final FaultScene scene;

  FaultStanding(FaultServices services, FaultScene scene) {
    this.services = services;
    this.scene = scene;
  }

  TaskState task() {
    return services.current().state().task(scene.task().id()).orElseThrow();
  }

  String standing() {
    TaskState task = task();
    TaskStop stop = task.work().stop();
    return task.standing().status()
        + " "
        + task.standing().report()
        + (stop == null ? "" : " stopped " + stop.trigger());
  }

  String outcome() {
    if (scene.deploy().isDeployed()) {
      return "deploys";
    }
    TaskState task = task();
    TaskStop stop = task.work().stop();
    return stop != null ? "stops " + stop.trigger() : "stalls " + task.standing().status();
  }
}
