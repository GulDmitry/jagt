package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestPollingTaskBuilder.pollingTask;
import static dev.jagt.orchestrator.job.review.TestAutoReviewSchedulerBuilder.autoReviewScheduler;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AutoReviewSchedulerTest {

  @TempDir private Path root;

  private StateService state;
  private AutoReviewScheduler scheduler;
  private ReviewSweepService sweep;
  private FakeJobFaults faults;
  private TaskState due;
  private long now;

  @BeforeEach
  void schedulerOverAnEmptyStateWithAutoReviewOn() {
    state = stateService().withRoot(root).build();
    sweep = mock(ReviewSweepService.class);
    faults = new FakeJobFaults();
    TestAutoReviewSchedulerBuilder builder = autoReviewScheduler().withRoot(root);
    when(sweep.sweep(any())).thenReturn(builder.pendingSweep());
    scheduler =
        builder.build(
            state,
            new TestFixedConfigServiceBuilder(builder.enabledConfig()).build(),
            sweep,
            Runnable::run,
            new FakeClock(),
            faults);
    now = new FakeClock().millis();
    due = builder.dueTask(now);
  }

  @Test
  void sweepsDueTask() {
    state.putTask("ABC-1", due);

    scheduler.run();

    verify(sweep).sweep("ABC-1");
  }

  @Test
  void reportsAsItsJobsFailureSweepThatThrew() {
    state.putTask("ABC-1", due);
    when(sweep.sweep("ABC-1")).thenThrow(new PortFailure("host down"));

    scheduler.run();

    assertThat(faults.causes()).containsExactly("host down");
  }

  @Test
  void booksNoFailureWhereTheAssistantBreakerIsOpen() {
    state.putTask("ABC-1", due);
    when(sweep.sweep("ABC-1")).thenThrow(new AssistantUnavailable("the provider failed"));

    scheduler.run();

    assertThat(faults.causes()).isEmpty();
  }

  @Test
  void keepsPollingRoundThatCameBackCleanUntilSomebodyApprovesIt() {
    state.putTask(
        "ABC-1",
        pollingTask()
            .withStatus(TaskStatus.REVIEWED)
            .withMrCreatedAt(now - Duration.ofMinutes(61).toMillis())
            .withLastPolledAt(now - Duration.ofMinutes(61).toMillis())
            .build());

    scheduler.run();

    verify(sweep).sweep("ABC-1");
  }

  @Test
  void pollsNothingWhenTheInstallHasAutoReviewOff() {
    scheduler =
        autoReviewScheduler()
            .withRoot(root)
            .build(state, new TestFixedConfigServiceBuilder(ConfigFile.defaults()).build(), sweep);
    state.putTask(
        "ABC-1", pollingTask().withMrCreatedAt(now - Duration.ofHours(1).toMillis()).build());

    scheduler.run();

    verifyNoInteractions(sweep);
  }

  @Test
  void sweepsNothingWhereTheTaskMadeTwentyUnattendedMovesInTheHour() {
    List<StatusChange> moves =
        java.util.stream.IntStream.range(0, 20)
            .mapToObj(i ->
                new StatusChange(TaskStatus.CI_POLLING, now - 1_000L - i, ActionOrigin.AUTO_REVIEW))
            .toList();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .standing(sb -> sb.history(moves))
            .round(rb ->
                rb.autoReview(true)
                    .mrCreatedAt(due.round().mrCreatedAt())
                    .lastPolledAt(due.round().lastPolledAt()))
            .build());

    scheduler.run();

    verify(sweep, never()).sweep("ABC-1");
  }
}
