package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class JobExecutionOutcomeTest {

  private final JobSchedulerWorldModel world = JobSchedulerWorldModel.of();

  @Test
  void jobShowsFailedWithItsCauseWhenItsRunReturnsFaulted() {
    doReturn(JobOutcome.faulted("host unreachable")).when(world.job()).run();
    world.start(world.jobs());

    world.runWork(1);

    assertThat(world.jobs().summary(1_000).failing())
        .containsExactly("poll-reviews: host unreachable");
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void aFaultedCauseIsWarnedOnceWhenEveryRunReturnsIt() {
    doReturn(JobOutcome.faulted("host unreachable")).when(world.job()).run();
    world.start(world.jobs());
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      world.runWork(3);

      assertThat(log.events())
          .filteredOn(event -> event.getLevel().isGreaterOrEqual(Level.INFO))
          .extracting(ILoggingEvent::getLevel)
          .containsExactly(Level.WARN);
    }
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void aRanRunLeavesTheJobClean() {
    doReturn(JobOutcome.ran()).when(world.job()).run();
    world.start(world.jobs());

    world.runWork(1);

    assertThat(world.jobs().summary(1_000).failing()).isEmpty();
  }

  @Test
  void aFaultedJobIsCleanWhenItsNextRunReturnsRan() {
    doReturn(JobOutcome.faulted("host unreachable"))
        .doReturn(JobOutcome.ran())
        .when(world.job())
        .run();
    world.start(world.jobs());

    world.runWork(2);

    assertThat(world.jobs().summary(1_000).failing()).isEmpty();
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void aGoneRunIsLoggedAtInfoAndLeavesTheJobClean() {
    doReturn(JobOutcome.gone("ABC-42 folder removed by done")).when(world.job()).run();
    world.start(world.jobs());
    try (FakeLogCapture log = new FakeLogCapture(JobExecution.class)) {
      world.runWork(1);

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getMessage()).isEqualTo("job dropped");
          });
    }
    assertThat(world.jobs().summary(1_000).failing()).isEmpty();
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void aSkippedRunLogsNothingAboveDebugAndLeavesTheJobClean() {
    doReturn(JobOutcome.skipped("a start waits on memory")).when(world.job()).run();
    world.start(world.jobs());
    try (FakeLogCapture log = new FakeLogCapture(JobExecution.class)) {
      world.runWork(1);

      assertThat(log.events())
          .filteredOn(event -> event.getLevel().isGreaterOrEqual(Level.INFO))
          .isEmpty();
    }
    assertThat(world.jobs().summary(1_000).failing()).isEmpty();
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void aRunThatReturnsNothingShowsFailed() {
    doReturn(null).when(world.job()).run();
    world.start(world.jobs());

    world.runWork(1);

    assertThat(world.jobs().summary(1_000).failing())
        .containsExactly("poll-reviews: the run returned no outcome");
  }
}
