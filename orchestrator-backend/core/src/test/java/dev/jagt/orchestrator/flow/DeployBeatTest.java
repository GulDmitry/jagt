package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeployBeatTest {

  private static final DeployMoves DEPLOYS =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {})
          .deploys();

  private final TaskState task = TaskStateBuilder.of("a", "/wt", TaskStatus.DEPLOYED).build();
  private final TaskState opened =
      DEPLOYS.deployStepped(
          task, new DeployStep.Opened(List.of(Deployment.Target.of("a", "dev"))), 1_000);
  private final TaskState merged =
      DEPLOYS.deployStepped(opened, new DeployStep.Merged("a", "cafe"), 1_100);

  @Test
  void aPressOpensTheBeatAtItsOwnTimeWithNoRedRead() {
    assertThat(opened.standing().beats().get("DEPLOY"))
        .extracting(StepBeat::since, StepBeat::lastAt, StepBeat::reds)
        .containsExactly(1_000L, 1_000L, 0);
  }

  @Test
  void aLaterStepCountsTheDeadlineAfreshAndKeepsWhenTheBeatBegan() {
    assertThat(merged.standing().beats().get("DEPLOY"))
        .extracting(StepBeat::since, StepBeat::lastAt, StepBeat::reds)
        .containsExactly(1_000L, 1_100L, 0);
  }

  @Test
  void aReRunSpendsOneRedRead() {
    TaskState retried = DEPLOYS.deployStepped(merged, new DeployStep.Retried("a", "cafe"), 1_200);

    assertThat(retried.standing().beats().get("DEPLOY"))
        .extracting(StepBeat::since, StepBeat::lastAt, StepBeat::reds)
        .containsExactly(1_000L, 1_200L, 1);
  }

  @Test
  void aReadThatListedPipelinesOfAnOpenBeatCountsTheDeadlineAfreshSpendingNoRead() {
    TaskState read = DEPLOYS.deployStepped(merged, new DeployStep.ReadOn(null), 1_300);

    assertThat(read.standing().beats().get("DEPLOY"))
        .extracting(StepBeat::since, StepBeat::lastAt, StepBeat::reds)
        .containsExactly(1_000L, 1_300L, 0);
  }

  @Test
  void readThatCouldNotListPipelineIsNoSign() {
    TaskState read = DEPLOYS.deployStepped(merged, new DeployStep.ReadOn("host down"), 1_300);

    assertThat(read.standing().beats().get("DEPLOY"))
        .extracting(StepBeat::lastAt)
        .isEqualTo(1_100L);
  }

  @Test
  void aReadWithNoBeatOpenOpensNone() {
    TaskState read = DEPLOYS.deployStepped(task, new DeployStep.ReadOn(null), 1_300);

    assertThat(read.standing().beats()).doesNotContainKey("DEPLOY");
  }

  @Test
  void theGreenPipelinesEndTheBeat() {
    TaskState green = DEPLOYS.deployStepped(merged, new DeployStep.Green(), 1_400);

    assertThat(green.standing().beats()).doesNotContainKey("DEPLOY");
  }
}
