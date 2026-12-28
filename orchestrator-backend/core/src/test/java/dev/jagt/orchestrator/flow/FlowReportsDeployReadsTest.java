package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.List;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class FlowReportsDeployReadsTest {

  private final TaskReducer reducer = TestFlowReportsBuilder.reports().reducer();

  private final ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> write =
      ArgumentCaptor.captor();

  private final Deployment.Target mergedWeb =
      Deployment.Target.of("web", "dev").withMerge("0123456789abcdef");

  private final ReducingStore stateService = mock(ReducingStore.class);

  private final DeployReports deploys = TestFlowReportsBuilder.reports().deploys(stateService);

  @Test
  void dropsRedDeployReadTakenBeforeTheFixLandedOnTheDeployBranch() {
    TaskState fixed =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .work(wb -> wb.deployment(Deployment.defaults().withTargets(List.of(mergedWeb))))
            .build();

    deploys.deployRed(
        "ABC-1",
        new Generation(Generation.Kind.DEPLOY_COMMIT, "web@aaaa"),
        "web",
        "deploy pipeline red");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    assertThat(write.getValue().apply(reducer, fixed)).isEqualTo(fixed);
  }

  @Test
  void dropsGreenDeployReadTakenBeforeTheFixLandedOnTheDeployBranch() {
    TaskState fixed =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .work(wb -> wb.deployment(Deployment.defaults().withTargets(List.of(mergedWeb))))
            .build();

    deploys.deployGreen("ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, "web@aaaa"));

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    assertThat(write.getValue().apply(reducer, fixed)).isEqualTo(fixed);
  }

  @Test
  void dropsBareDeployReadTakenBeforeTheFixLandedOnTheDeployBranch() {
    TaskState fixed =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .work(wb -> wb.deployment(Deployment.defaults().withTargets(List.of(mergedWeb))))
            .build();

    deploys.deployBare(
        "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, "web@aaaa"), List.of("web"));

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    assertThat(write.getValue().apply(reducer, fixed)).isEqualTo(fixed);
  }

  @Test
  void dropsUnlistedDeployReadTakenBeforeTheFixLandedOnTheDeployBranch() {
    TaskState fixed =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .work(wb -> wb.deployment(Deployment.defaults().withTargets(List.of(mergedWeb))))
            .build();

    deploys.deployReadOn("ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, "web@aaaa"), "web");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    assertThat(write.getValue().apply(reducer, fixed)).isEqualTo(fixed);
  }

  @Test
  void writesTheLineTheDeployedTaskWaitsOnWithoutHistoryStep() {
    TaskState deployed = TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build();
    deploys.deployLine(
        "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, ""), "waiting on its pipeline");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    TaskState said = write.getValue().apply(reducer, deployed);
    assertThat(said.standing().message()).isEqualTo("waiting on its pipeline");
    assertThat(said.standing().history()).hasSameSizeAs(deployed.standing().history());
  }

  @Test
  void leavesTheLineOfTaskNotLiveOnTheDeployBranch() {
    deploys.deployLine(
        "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, ""), "waiting on its pipeline");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    TaskState working = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    assertThat(write.getValue().apply(reducer, working)).isSameAs(working);
  }

  @Test
  void leavesDeployedTaskDeployedWithTheRedLineForTheTickToHandBack() {
    deploys.deployRed(
        "ABC-1",
        new Generation(Generation.Kind.DEPLOY_COMMIT, "web@0123456789abcdef"),
        "web",
        "deploy pipeline red");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    TaskState read =
        write
            .getValue()
            .apply(
                reducer,
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
                    .work(
                        wb -> wb.deployment(Deployment.defaults().withTargets(List.of(mergedWeb))))
                    .build());
    assertThat(read.standing().status()).isEqualTo(TaskStatus.DEPLOYED);
    assertThat(read.standing().message()).isEqualTo("deploy pipeline red");
  }
}
