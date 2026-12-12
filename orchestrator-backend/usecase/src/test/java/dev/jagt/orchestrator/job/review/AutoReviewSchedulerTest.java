package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestPollingTaskBuilder.pollingTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.AutoReviewCadence;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AutoReviewSchedulerTest {

  private static final AutoReviewCadence CADENCE =
      new AutoReviewCadence(true, Duration.ofHours(24), 10, 60, 240);
  private static final long NOW = 1_000_000_000_000L;

  @TempDir private Path root;

  private StateService state;
  private AutoReviewScheduler scheduler;
  private ReviewSweepService sweep;
  private ConfigService config;
  private FakeJobFaults faults;
  private TaskState due;
  private long now;

  @BeforeEach
  void schedulerOverAnEmptyStateWithAutoReviewOn() {
    FakeAutoReviewWorld world = new FakeAutoReviewWorld(root);
    state = world.getState();
    scheduler = world.getScheduler();
    sweep = world.getSweep();
    config = world.getConfig();
    faults = world.getFaults();
    due = world.getDue();
    now = world.getNow();
  }

  @ParameterizedTest
  @CsvSource(
      nullValues = "null",
      value = {
        "http://mr/1, true, 999998800000, 999998800000, POLL",
        "http://mr/1, true, 999998800000, 999999880000, SKIP",
        "http://mr/1, true, 999910000000, 0, WINDOW_ELAPSED",
        "http://mr/1, false, 999998800000, 0, SKIP",
        "null, true, 999998800000, 0, SKIP",
        "http://mr/1, true, 1000000000000, 999999400000, POLL"
      })
  void decidesFromTheOptInTheRequestAndTheRoundsClocks(
      String mrUrl,
      boolean autoReview,
      long mrCreatedAt,
      long lastPolledAt,
      AutoReviewScheduler.Action expected) {
    TaskState task =
        pollingTask()
            .withMrUrl(mrUrl)
            .withAutoReview(autoReview)
            .withMrCreatedAt(mrCreatedAt)
            .withLastPolledAt(lastPolledAt)
            .build();

    assertThat(AutoReviewScheduler.decide(task, CADENCE, NOW)).isEqualTo(expected);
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
    when(config.load()).thenReturn(ConfigFile.defaults());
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
            .mrUrl("http://mr/1")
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
