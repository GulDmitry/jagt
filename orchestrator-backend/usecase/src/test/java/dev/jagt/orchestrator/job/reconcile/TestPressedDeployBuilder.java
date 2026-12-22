package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;

import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Duration;
import java.util.List;
import lombok.With;

@With
public record TestPressedDeployBuilder(TaskStatus status, Deployment.Target target) {

  static final String TASK = "ABC-42";
  static final Deployment.Target OPEN = Deployment.Target.of("proj", "dev");
  static final Deployment.Target LANDED = OPEN.withMerge("abc1234");

  static TestPressedDeployBuilder pressedDeploy() {
    return new TestPressedDeployBuilder(TaskStatus.REVIEWED, OPEN);
  }

  void build(StateService state, FakeClock clock) {
    state.putTask(TASK, TaskStateBuilder.of("proj", "/wt", status).build());
    DeployStep.Opened opened = new DeployStep.Opened(List.of(target));
    state.reduce(
        TASK, (reducer, task) -> reducer.deploys().deployStepped(task, opened, clock.millis()));
  }

  Decision reconciled(StateService state, FakeClock clock) {
    return flowReports()
        .reconciliations(state, clock)
        .reconcile(
            TASK,
            Budgets.uniform(Duration.ofMinutes(5)),
            ConfigFile.defaults().arbiter().profile(),
            () -> false)
        .decision();
  }
}
