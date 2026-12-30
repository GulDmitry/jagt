package dev.jagt.orchestrator.flow.deploy;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.stop.TaskStop;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class ConflictEndingTest {

  @ParameterizedTest
  @EnumSource(Deployment.Cause.class)
  void everyConflictIsEndedBySomeRead(Deployment.Cause cause) {
    assertThat(ConflictEnding.of(cause)).isNotEmpty();
  }

  @ParameterizedTest
  @EnumSource(
      value = Deployment.Cause.class,
      names = {"MERGE", "REVERT"})
  void mergeOrRevertConflictIsNeverEndedByLaterGreenPipeline(Deployment.Cause cause) {
    assertThat(ConflictEnding.of(cause)).doesNotContain(ConflictEnding.LATER_GREEN);
  }

  @Test
  void revertConflictReadsNoRequest() {
    assertThat(ConflictEnding.of(Deployment.Cause.REVERT))
        .doesNotContain(ConflictEnding.REQUEST_CLOSED);
  }

  @Test
  void taskInNoConflictHasNothingToRead() {
    TaskState deployed = TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build();

    assertThat(ConflictEnding.of(deployed)).isEmpty();
  }

  @ParameterizedTest
  @EnumSource(value = TaskStop.Trigger.class, mode = EnumSource.Mode.EXCLUDE, names = "PAUSE")
  @Tag("scenario:deploy-check/a-later-green-pipeline-while-the-task-is-stopped")
  void laterGreenReadsUnderEveryStopButPause(TaskStop.Trigger trigger) {
    TaskState stopped =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
            .work(wb -> wb.stop(new TaskStop(trigger, 5, "evidence")))
            .build();

    assertThat(ConflictEnding.LATER_GREEN.readsUnder(stopped)).isTrue();
  }

  @ParameterizedTest
  @CsvSource({
    "LATER_GREEN,PAUSE,false",
    "REQUEST_CLOSED,STALLED,true",
    "STAGED_FIX,STALLED,true",
    "STAGED_FIX,PAUSE,false"
  })
  void readRunsOnlyUnderTheStopsItNames(
      ConflictEnding ending, TaskStop.Trigger trigger, boolean reads) {
    TaskState stopped =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
            .work(wb -> wb.stop(new TaskStop(trigger, 5, "evidence")))
            .build();

    assertThat(ending.readsUnder(stopped)).isEqualTo(reads);
  }
}
