package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeployMovesTest {

  private static final DeployMoves DEPLOYS =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {})
          .deploys();

  private final TaskState conflicted =
      DEPLOYS.deployStepped(
          DEPLOYS.deployStepped(
              TaskStateBuilder.of("api", "/wt", TaskStatus.DEPLOY_CONFLICT).build(),
              new DeployStep.Opened(List.of(Deployment.Target.of("api", "dev"))),
              1_000),
          new DeployStep.Conflicted("api", Deployment.Cause.MERGE),
          1_000);

  @Test
  void asksTheMasterOfStalledConflictOnlyOnce() {
    TaskState referred = DEPLOYS.conflictReferred(conflicted, "first", 2_000);

    TaskState again = DEPLOYS.conflictReferred(referred, "second", 3_000);

    assertThat(again.standing().message()).isEqualTo("first");
  }

  @Test
  void asksTheMasterOfStalledConflictThatWasNotAskedYet() {
    TaskState referred = DEPLOYS.conflictReferred(conflicted, "stalled", 2_000);

    assertThat(referred.standing().message()).isEqualTo("stalled");
  }
}
