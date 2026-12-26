package dev.jagt.orchestrator.job;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeTaskJob;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TaskJobTest {

  @Test
  void handsTaskJobOnlyTheTasksInTheStatusesItsWatchNames() {
    Map<String, TaskState> tasks = new LinkedHashMap<>();
    tasks.put("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());
    tasks.put("ABC-2", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    tasks.put("ABC-3", TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE).build());
    FakeTaskJob job = new FakeTaskJob(Watch.defaults().withStatuses(TaskStatus.NEW));

    job.runOn(tasks);

    assertThat(job.handed()).containsExactly("ABC-1");
  }

  @Test
  void handsStoppedTaskOnlyToTaskJobWhoseWatchNamesItsStopKind() {
    FakeTaskJob job = new FakeTaskJob(Watch.defaults().withStops(StopKind.HOST_READ));
    Map<String, TaskState> tasks = new LinkedHashMap<>();
    tasks.put(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.CHECKS, 1, "evidence")))
            .build());
    tasks.put(
        "ABC-2",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.WAIT, 1, "evidence")))
            .build());

    job.runOn(tasks);

    assertThat(job.handed()).containsExactly("ABC-1");
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void aTaskJobRunIsFaultedWithTheFirstCauseWhenSomeOfItsTasksFaulted() {
    Map<String, TaskState> tasks = new LinkedHashMap<>();
    tasks.put("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());
    tasks.put("ABC-2", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());
    tasks.put("ABC-3", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());
    FakeTaskJob job =
        new FakeTaskJob(
            Watch.defaults().withStatuses(TaskStatus.NEW),
            Map.of(
                "ABC-1", new JobOutcome.Gone("ABC-1 folder removed by done"),
                "ABC-2", JobOutcome.faulted("host unreachable"),
                "ABC-3", JobOutcome.faulted("token refused")));

    JobOutcome outcome = job.runOn(tasks);

    assertThat(outcome).isEqualTo(JobOutcome.faulted("host unreachable"));
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void aTaskJobRunIsGoneWhenOnlySomeOfItsTasksAreGone() {
    Map<String, TaskState> tasks = new LinkedHashMap<>();
    tasks.put("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());
    tasks.put("ABC-2", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());
    FakeTaskJob job =
        new FakeTaskJob(
            Watch.defaults().withStatuses(TaskStatus.NEW),
            Map.of("ABC-2", new JobOutcome.Gone("ABC-2 folder removed by done")));

    JobOutcome outcome = job.runOn(tasks);

    assertThat(outcome).isEqualTo(new JobOutcome.Gone("ABC-2 folder removed by done"));
  }

  @Test
  void aTaskJobRunIsRanWhenEveryTaskRan() {
    Map<String, TaskState> tasks = new LinkedHashMap<>();
    tasks.put("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());
    FakeTaskJob job = new FakeTaskJob(Watch.defaults().withStatuses(TaskStatus.NEW));

    JobOutcome outcome = job.runOn(tasks);

    assertThat(outcome).isEqualTo(JobOutcome.ran());
  }

  @Test
  void handsPausedTaskToNoTaskJobWhoseWatchNamesEveryOtherStop() {
    FakeTaskJob job = new FakeTaskJob(Watch.defaults().withStops(StopKind.withoutPause()));
    Map<String, TaskState> tasks = new LinkedHashMap<>();
    tasks.put(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.PAUSE, 1, "you paused it")))
            .build());
    tasks.put(
        "ABC-2",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.PACE, 1, "evidence")))
            .build());

    job.runOn(tasks);

    assertThat(job.handed()).containsExactly("ABC-2");
  }
}
