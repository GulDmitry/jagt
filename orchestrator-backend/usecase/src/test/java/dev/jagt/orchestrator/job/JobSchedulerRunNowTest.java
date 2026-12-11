package dev.jagt.orchestrator.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.support.SimpleTriggerContext;

class JobSchedulerRunNowTest {

  private final BackgroundJob job = mock(BackgroundJob.class);
  private final TaskScheduler scheduler = mock(TaskScheduler.class);
  private final StateService state = mock(StateService.class);
  private final ArgumentCaptor<Runnable> work = ArgumentCaptor.captor();
  private final ArgumentCaptor<Trigger> trigger = ArgumentCaptor.captor();
  private JobScheduler jobs;

  @BeforeEach
  void oneJobDeclared() {
    when(job.id()).thenReturn("poll-reviews");
    jobs =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(job), List.of(), new JobFaultBook()),
            scheduler,
            new FakeClock(),
            state,
            mock(BoardStop.class));
  }

  @Test
  void runsJobAskedForNowAtOnceInsteadOfAtItsInterval() {
    when(job.every()).thenReturn(Duration.ofMinutes(10));
    ScheduledFuture<?> waiting = mock(ScheduledFuture.class);
    doReturn(waiting).when(scheduler).schedule(any(Runnable.class), any(Trigger.class));
    JobScheduler fixed =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(job), List.of(), new JobFaultBook()),
            scheduler,
            Clock.fixed(Instant.ofEpochMilli(5_000), ZoneOffset.UTC),
            state,
            mock(BoardStop.class));
    fixed.start();

    fixed.runNow("poll-reviews");

    verify(waiting).cancel(false);
    verify(scheduler, times(2)).schedule(any(Runnable.class), trigger.capture());
    assertThat(trigger.getValue().nextExecution(new SimpleTriggerContext()))
        .isEqualTo(Instant.ofEpochMilli(5_000));
  }

  @Test
  void refusesToRunNowJobNobodyDeclared() {
    assertThatThrownBy(() -> jobs.runNow("archive-logs"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("No job 'archive-logs'")
        .hasMessageContaining("poll-reviews");
  }

  @Test
  void refusesToRunNowJobThatIsAlreadyRunningAndLeavesItsScheduleAlone() {
    jobs.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));
    doAnswer(
            _ -> {
              assertThatThrownBy(() -> jobs.runNow("poll-reviews"))
                  .isInstanceOf(IllegalStateException.class)
                  .hasMessageContaining("'poll-reviews' is running now");
              return null;
            })
        .when(job)
        .run();

    work.getValue().run();

    verify(job).run();
    verify(scheduler, times(1)).schedule(any(Runnable.class), any(Trigger.class));
  }

  @Test
  void neverStartsJobWhileItsPreviousRunIsStillGoing() {
    jobs.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));
    doAnswer(
            _ -> {
              work.getValue().run();
              return null;
            })
        .when(job)
        .run();

    work.getValue().run();

    verify(job, times(1)).run();
  }

  @Test
  void handsTaskJobTheTasksTheStateHoldsInsteadOfRunningItBare() {
    TaskJob taskJob = mock(TaskJob.class);
    when(taskJob.id()).thenReturn("task-job");
    Map<String, TaskState> tasks =
        Map.of("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());
    when(state.tasks()).thenReturn(tasks);
    JobScheduler withTaskJob =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(taskJob), List.of(), new JobFaultBook()),
            scheduler,
            new FakeClock(),
            state,
            mock(BoardStop.class));
    withTaskJob.start();
    verify(scheduler).schedule(work.capture(), any(Trigger.class));

    work.getValue().run();

    verify(taskJob).runOn(tasks);
    verify(taskJob, never()).run();
  }

  @Test
  void schedulesTheJobsSourceHoldsBesideTheDeclaredOnes() {
    BackgroundJob sourced = mock(BackgroundJob.class);
    when(sourced.id()).thenReturn("audit-check");

    JobScheduler both =
        new JobScheduler(
            new JobScheduler.Catalog(
                List.of(job), List.of(() -> List.of(sourced)), new JobFaultBook()),
            scheduler,
            new FakeClock(),
            state,
            mock(BoardStop.class));

    assertThat(both.statuses(1_000))
        .extracting(JobScheduler.Status::id)
        .containsExactly("poll-reviews", "audit-check");
  }
}
