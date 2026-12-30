package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class FlowReportsRedPipelineTest {

  private final Deployment.Target mergedWeb =
      Deployment.Target.of("web", "dev").withMerge("0123456789abcdef");

  private final ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> write =
      ArgumentCaptor.captor();

  private final ReducingStore stateService = mock(ReducingStore.class);

  private final DeployReports deploys = TestFlowReportsBuilder.reports().deploys(stateService);

  private final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @Test
  void leavesDeployAlreadyStandingInConflictAsItIs() {
    deploys.deployRed(
        "ABC-1",
        new Generation(Generation.Kind.DEPLOY_COMMIT, "web@0123456789abcdef"),
        "web",
        "deploy pipeline red");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    TaskState conflicted =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .work(wb ->
                wb.deployment(
                    Deployment.defaults()
                        .withTargets(
                            List.of(
                                mergedWeb.withConflict(Conflict.of(Deployment.Cause.MERGE, 1))))))
            .build();
    assertThat(write.getValue().apply(reducer, conflicted)).isSameAs(conflicted);
  }

  @Test
  void recordsTheRedPipelineAsTheCauseTheDeployWaitsOn() {
    deploys.deployRed(
        "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, ""), "web", "deploy pipeline red");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    Deployment recorded =
        Deployment.defaults()
            .withTargets(java.util.List.of(Deployment.Target.of("web", "dev").withPushedAt(5)));
    TaskState handed =
        write
            .getValue()
            .apply(
                reducer,
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
                    .work(wb -> wb.deployment(recorded))
                    .build());
    assertThat(
            Objects.requireNonNull(
                    Objects.requireNonNull(handed.work().deployment())
                        .conflictedTarget()
                        .get()
                        .progress()
                        .conflict())
                .cause())
        .isEqualTo(Deployment.Cause.RED_PIPELINE);
  }

  @ParameterizedTest
  @CsvSource({
    "BUDGET,deployed to dev,true",
    "UNOWNED,'deployed to dev; the conflict ended, so its stop ended',false"
  })
  @Tag("scenario:deploy-check/a-later-green-pipeline-while-the-task-is-stopped")
  void recordsRedPipelineHoldEndedWithItsLineAndLandsNoStatus(
      TaskStop.Trigger trigger, String line, boolean stillStopped) {
    deploys.deployRedDisproved(
        "ABC-1",
        new Generation(Generation.Kind.DEPLOY_COMMIT, "web@0123456789abcdef"),
        "deployed to dev");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    Deployment held =
        Deployment.defaults()
            .withTargets(
                java.util.List.of(
                    mergedWeb.withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1))));
    TaskState recorded =
        write
            .getValue()
            .apply(
                reducer,
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
                    .work(wb -> wb.deployment(held).stop(new TaskStop(trigger, 5, "stopped")))
                    .build());
    assertThat(recorded.standing().status()).isEqualTo(TaskStatus.DEPLOY_CONFLICT);
    assertThat(recorded.standing().message()).isEqualTo(line);
    assertThat(recorded.work().stopped()).isEqualTo(stillStopped);
    assertThat(Objects.requireNonNull(recorded.work().deployment()).heldByRedPipeline()).isFalse();
  }

  @Test
  void keepsRedPipelineHoldWhereTheFixLandedAfterTheLaterPipelineWasRead() {
    deploys.deployRedDisproved(
        "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, "web@aaaa"), "deployed to dev");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    Deployment held =
        Deployment.defaults()
            .withTargets(
                java.util.List.of(
                    mergedWeb.withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1))));
    TaskState conflicted =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
            .work(wb -> wb.deployment(held))
            .build();
    assertThat(write.getValue().apply(reducer, conflicted)).isEqualTo(conflicted);
  }

  @Test
  void leavesConflictOfMergeStandingWhateverTheDeployBranchPipelinesSay() {
    deploys.deployRedDisproved(
        "ABC-1",
        new Generation(Generation.Kind.DEPLOY_COMMIT, "web@0123456789abcdef"),
        "deployed to dev");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    Deployment held =
        Deployment.defaults()
            .withTargets(
                java.util.List.of(mergedWeb.withConflict(Conflict.of(Deployment.Cause.MERGE, 1))));
    TaskState conflicted =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
            .work(wb -> wb.deployment(held))
            .build();
    assertThat(write.getValue().apply(reducer, conflicted)).isSameAs(conflicted);
  }

  @Test
  void recordsNoRedOnTaskNotLiveOnTheDeployBranch() {
    deploys.deployRed(
        "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, ""), "web", "deploy pipeline red");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    TaskState reverted = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVERTED).build();
    assertThat(write.getValue().apply(reducer, reverted)).isSameAs(reverted);
  }
}
