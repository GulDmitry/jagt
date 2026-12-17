package dev.jagt.orchestrator.flow.capability;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WatchTest {

  @Test
  void admitsAnyUnstoppedTaskWhereNoRegionIsNamed() {
    TaskState unstopped = TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_FAILED).build();

    assertThat(Watch.defaults().admits(unstopped)).isTrue();
  }

  @ParameterizedTest
  @CsvSource({"NEW,true", "IN_PROGRESS,false", "DONE,false"})
  void admitsTaskOnlyInNamedStatus(TaskStatus status, boolean admitted) {
    TaskState task = TaskStateBuilder.of("proj", "/wt", status).build();

    assertThat(Watch.defaults().withStatuses(TaskStatus.NEW).admits(task)).isEqualTo(admitted);
  }

  @ParameterizedTest
  @CsvSource({"UNDELIVERED,true", "CHECKS,false"})
  void admitsStoppedTaskOnlyWhereItsStopEndsAsNamed(TaskStop.Trigger trigger, boolean admitted) {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(trigger, 1, "evidence")))
            .build();

    assertThat(Watch.defaults().withStops(StopKind.SESSION_ALIVE).admits(task)).isEqualTo(admitted);
  }

  @Test
  void refusesStoppedTaskWhereNoStopIsNamed() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.PACE, 1, "evidence")))
            .build();

    assertThat(Watch.defaults().admits(task)).isFalse();
  }

  @ParameterizedTest
  @CsvSource({"PAUSE,false", "PACE,true"})
  void refusesPausedTaskToWatchOfEveryOtherStop(TaskStop.Trigger trigger, boolean admitted) {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(trigger, 1, "evidence")))
            .build();

    assertThat(Watch.defaults().withStops(StopKind.withoutPause()).admits(task))
        .isEqualTo(admitted);
  }

  @ParameterizedTest
  @CsvSource({"PLAIN,true", "QUESTION,false"})
  void leavesOutReportThatAsksWhenTheWatchExcludesIt(AgentReport report, boolean admitted) {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
            .standing(sb -> sb.report(report))
            .build();

    assertThat(Watch.defaults().withReports(said -> !said.asks()).admits(task)).isEqualTo(admitted);
  }
}
