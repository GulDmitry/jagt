package dev.jagt.orchestrator.flow.capability;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class FactsTest {

  @Nested
  class Projections {
    @Test
    void projectsEveryTaskAsHavingNoLiveAgentSoDashboardSpawnsNoProbe() {
      TaskState task = TaskState.builder("proj", "/wt", TaskStatus.SHIPPING).build();

      assertThat(Facts.projected(task).hold().agentLive().getAsBoolean()).isFalse();
    }

    @Test
    void projectsTaskHoldingTwoRepositoriesAsHoldingSeveral() {
      TaskState task =
          TaskState.builder(
                  List.of(TaskRepo.of("api", "/wt"), TaskRepo.of("web", "/wt2")),
                  TaskStatus.IN_PROGRESS)
              .build();

      assertThat(Facts.projected(task).workspace().severalRepos()).isTrue();
    }

    @Test
    void projectsTaskHoldingOneRepositoryAsHoldingNoSeveral() {
      TaskState task = TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS).build();

      assertThat(Facts.projected(task).workspace().severalRepos()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
      "success,b2,b2,true",
      "running,b2,b2,false",
      "success,a1,b2,false",
      "none,b2,b2,true"
    })
    void projectsChecksGreenOnlyWhereTheHeadsChecksReadGreenOrListNone(
        String pipeline, String checksTip, String headTip, boolean green) {
      TaskState task =
          TaskState.builder("proj", "/wt", TaskStatus.REVIEWED)
              .pipelineStatus(pipeline)
              .checksTip(checksTip)
              .headTip(headTip)
              .build();

      assertThat(Facts.projected(task).delivery().checksGreen()).isEqualTo(green);
    }

    @Test
    void projectsNoChecksGreenOnceTheReadAfterTheGreenFailed() {
      TaskState task =
          TaskState.builder("proj", "/wt", TaskStatus.REVIEWED)
              .pipelineStatus("success")
              .checksTip("b2")
              .headTip("b2")
              .checksUnread(List.of(new ChecksUnread(0, "down")))
              .build();

      assertThat(Facts.projected(task).delivery().checksGreen()).isFalse();
    }
  }

  @Nested
  class LiftTiers {
    @ParameterizedTest
    @EnumSource(
        value = TaskStop.Trigger.class,
        names = {"UNCHANGED_FAILURE"})
    void liftsOnNextTierOnRepeatedFailureWhenTheLadderHasOneAbove(TaskStop.Trigger trigger) {
      TaskState task =
          TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS)
              .stop(new TaskStop(trigger, 1_000, "same failure"))
              .build()
              .withTier(new ModelTier(List.of("sonnet", "opus"), 0));

      assertThat(Facts.liftsOnNextTier(task)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(
        value = TaskStop.Trigger.class,
        names = {
          "PAUSE",
          "CHECKS",
          "INFRA",
          "PACE",
          "MISS",
          "STALLED",
          "SHIPS",
          "ROUNDS",
          "ACCEPTANCE_FAILED"
        })
    void liftsOnItsOwnTierOnAnyOtherStop(TaskStop.Trigger trigger) {
      TaskState task =
          TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS)
              .stop(new TaskStop(trigger, 1_000, "waiting"))
              .build()
              .withTier(new ModelTier(List.of("sonnet", "opus"), 0));

      assertThat(Facts.liftsOnNextTier(task)).isFalse();
    }

    @Test
    void liftsOnItsOwnTierOnTheLastTier() {
      TaskState task =
          TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS)
              .stop(new TaskStop(TaskStop.Trigger.UNCHANGED_FAILURE, 1_000, "rounds"))
              .build()
              .withTier(new ModelTier(List.of("sonnet", "opus"), 1));

      assertThat(Facts.liftsOnNextTier(task)).isFalse();
    }

    @Test
    void liftsOnNoTierWithoutStop() {
      TaskState task =
          TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS)
              .build()
              .withTier(new ModelTier(List.of("sonnet", "opus"), 0));

      assertThat(Facts.liftsOnNextTier(task)).isFalse();
    }

    @Test
    void liftsOnItsOwnTierForSessionWithNoLadder() {
      TaskState task =
          TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS)
              .stop(new TaskStop(TaskStop.Trigger.UNCHANGED_FAILURE, 1_000, "rounds"))
              .build();

      assertThat(Facts.liftsOnNextTier(task)).isFalse();
    }
  }

  @Nested
  class ChecksNobodyRan {
    @ParameterizedTest
    @CsvSource({
      "running, true",
      "failed, true",
      "success, false",
    })
    void checksNobodyRanStandUntilGreenPipelineReadEndsThem(String pipeline, boolean stands) {
      TaskState task =
          TaskState.builder("proj", "/wt", TaskStatus.REVIEWED)
              .pipelineStatus(pipeline)
              .unverified(List.of("lint"))
              .build();

      assertThat(Facts.unverifiedStands(task)).isEqualTo(stands);
      assertThat(Facts.projected(task).delivery().unverified()).isEqualTo(stands);
    }

    @Test
    void checksNobodyRanStandWhereNoPipelineCoversThem() {
      TaskState task =
          TaskState.builder("proj", "/wt", TaskStatus.REVIEWED).unverified(List.of("lint")).build();

      assertThat(Facts.unverifiedStands(task)).isTrue();
    }

    @Test
    void noCheckNobodyRanStandsWhereTheSessionNamedNone() {
      TaskState task = TaskState.builder("proj", "/wt", TaskStatus.REVIEWED).build();

      assertThat(Facts.unverifiedStands(task)).isFalse();
    }

    @Test
    void checksNobodyRanEndWithTheDeployTheHumanPressed() {
      TaskState task =
          TaskState.builder("proj", "/wt", TaskStatus.DEPLOYED)
              .unverified(List.of("lint"))
              .deployment(
                  new Deployment(
                      1,
                      List.of(Deployment.Target.of("proj", "dev").withMerge("cafebabe1234")),
                      1,
                      null))
              .build();

      assertThat(Facts.unverifiedStands(task)).isFalse();
    }

    @Test
    void resetKeepsTheChecksNobodyRan() {
      TaskState task =
          TaskState.builder("proj", "/wt", TaskStatus.REVIEWED)
              .unverified(List.of("lint"))
              .build()
              .withChecksReset();

      assertThat(task.checks().unverified()).containsExactly("lint");
    }
  }
}
