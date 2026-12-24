package dev.jagt.orchestrator.job.tracker.event;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import java.util.List;
import org.junit.jupiter.api.Test;

class TrackerEdgesTest {

  private final TaskState working =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();

  @Test
  void reachesTakenForTaskTheStateDidNotHold() {
    assertThat(TrackerEdges.reached(null, working)).containsExactly(TrackerEvent.TAKEN);
  }

  @Test
  void reachesNothingWhereTheTaskStandsAsItStood() {
    assertThat(TrackerEdges.reached(working, working)).isEmpty();
  }

  @Test
  void reachesRequestOpenedWhenTheTaskGetsItsFirstRequest() {
    TaskState opened =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/r/7")))
            .build();

    assertThat(TrackerEdges.reached(working, opened)).containsExactly(TrackerEvent.REQUEST_OPENED);
  }

  @Test
  void reachesNoRequestOpenedWhereRequestAlreadyStood() {
    TaskState before =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/r/7")))
            .build();
    TaskState after =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_FAILED)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/r/7")))
            .build();

    assertThat(TrackerEdges.reached(before, after)).isEmpty();
  }

  @Test
  void reachesDeployedWhenTheTaskMovesToDeployed() {
    TaskState deployed = TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build();

    assertThat(TrackerEdges.reached(working, deployed)).containsExactly(TrackerEvent.DEPLOYED);
  }

  @Test
  void reachesStoppedWhenStopIsSet() {
    TaskState stalled =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.STALLED, 7L, "same round")))
            .build();

    assertThat(TrackerEdges.reached(working, stalled)).containsExactly(TrackerEvent.STOPPED);
  }

  @Test
  void reachesNoStoppedWhereTheStopWasAlreadySet() {
    TaskState stalled =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.STALLED, 7L, "same round")))
            .build();

    assertThat(TrackerEdges.reached(stalled, stalled)).isEmpty();
  }

  @Test
  void countsTaskAsFinishedOnceItLeftTheStartingStatus() {
    TaskState starting = TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build();

    assertThat(TrackerEdges.finished(working)).isTrue();
    assertThat(TrackerEdges.finished(starting)).isFalse();
  }
}
