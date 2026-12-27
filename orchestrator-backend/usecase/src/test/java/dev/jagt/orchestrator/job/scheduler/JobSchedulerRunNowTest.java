package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.TaskJob;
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
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.support.SimpleTriggerContext;

class JobSchedulerRunNowTest {

  private final JobSchedulerWorldModel world = JobSchedulerWorldModel.of();

  @Test
  void runsJobAskedForNowAtOnceInsteadOfAtItsInterval() {
    when(world.job().every()).thenReturn(Duration.ofMinutes(10));
    ScheduledFuture<?> waiting = mock(ScheduledFuture.class);
    doReturn(waiting).when(world.scheduler()).schedule(any(Runnable.class), any(Trigger.class));
    JobScheduler fixed =
        world.scheduling(
            Clock.fixed(Instant.ofEpochMilli(5_000), ZoneOffset.UTC),
            new JobFaultBook(),
            world.job());
    fixed.start();

    fixed.runNow("poll-reviews");

    verify(waiting).cancel(false);
    verify(world.scheduler(), times(2)).schedule(any(Runnable.class), world.trigger().capture());
    assertThat(world.trigger().getValue().nextExecution(new SimpleTriggerContext()))
        .isEqualTo(Instant.ofEpochMilli(5_000));
  }

  @Test
  void showsTheJobDueNowAfterRunNowWhereItsIntervalIsTenMinutes() {
    when(world.job().every()).thenReturn(Duration.ofMinutes(10));
    world.jobs().start();
    verify(world.scheduler()).schedule(any(Runnable.class), world.trigger().capture());
    world.trigger().getValue().nextExecution(world.ranAtOneSecond());

    world.jobs().runNow("poll-reviews");

    assertThat(world.jobs().statuses(1_000).getFirst().nextRunAt()).isEqualTo(1_000L);
  }

  @Test
  void refusesToRunNowJobNobodyDeclared() {
    assertThatThrownBy(() -> world.jobs().runNow("archive-logs"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("No job 'archive-logs'")
        .hasMessageContaining("poll-reviews");
  }

  @Test
  void refusesToRunNowJobThatIsAlreadyRunningAndLeavesItsScheduleAlone() {
    world.jobs().start();
    verify(world.scheduler()).schedule(world.work().capture(), any(Trigger.class));
    doAnswer(
            _ -> {
              assertThatThrownBy(() -> world.jobs().runNow("poll-reviews"))
                  .isInstanceOf(IllegalStateException.class)
                  .hasMessageContaining("'poll-reviews' is running now");
              return null;
            })
        .when(world.job())
        .run();

    world.work().getValue().run();

    verify(world.job()).run();
    verify(world.scheduler(), times(1)).schedule(any(Runnable.class), any(Trigger.class));
  }

  @Test
  void neverStartsJobWhileItsPreviousRunIsStillGoing() {
    world.jobs().start();
    verify(world.scheduler()).schedule(world.work().capture(), any(Trigger.class));
    doAnswer(
            _ -> {
              world.work().getValue().run();
              return null;
            })
        .when(world.job())
        .run();

    world.work().getValue().run();

    verify(world.job(), times(1)).run();
  }

  @Test
  void handsTaskJobTheTasksTheStateHoldsInsteadOfRunningItBare() {
    TaskJob taskJob = mock(TaskJob.class);
    when(taskJob.id()).thenReturn("task-job");
    Map<String, TaskState> tasks =
        Map.of("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());
    when(world.state().tasks()).thenReturn(tasks);
    JobScheduler withTaskJob = world.scheduling(taskJob);
    withTaskJob.start();
    verify(world.scheduler()).schedule(world.work().capture(), any(Trigger.class));

    world.work().getValue().run();

    verify(taskJob).runOn(tasks);
  }

  @Test
  void schedulesTheJobsSourceHoldsBesideTheDeclaredOnes() {
    BackgroundJob sourced = mock(BackgroundJob.class);
    when(sourced.id()).thenReturn("audit-check");

    JobScheduler both =
        new JobScheduler(
            new JobScheduler.Catalog(List.of(world.job()), List.of(() -> List.of(sourced))),
            world.scheduler(),
            JobSchedulerWorldModel.runner(
                new FakeClock(), new JobFaultBook(), world.state(), mock(BoardStop.class)));

    assertThat(both.statuses(1_000))
        .extracting(JobScheduler.Status::id)
        .containsExactly("poll-reviews", "audit-check");
  }
}
