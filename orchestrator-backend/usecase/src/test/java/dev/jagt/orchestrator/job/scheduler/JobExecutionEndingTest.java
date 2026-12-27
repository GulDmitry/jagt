package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class JobExecutionEndingTest {

  private final JobSchedulerWorldModel world = JobSchedulerWorldModel.of();

  static Stream<JobOutcome> outcomes() {
    return Stream.of(
        JobOutcome.ran(),
        JobOutcome.faulted("host unreachable"),
        JobOutcome.gone("ABC-42 folder removed by done"),
        JobOutcome.skipped("a start waits on memory"));
  }

  @ParameterizedTest
  @MethodSource("outcomes")
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void everyRunLogsItsEndingWhateverTheOutcome(JobOutcome outcome) {
    doReturn(outcome).when(world.job()).run();
    world.start(world.jobs());
    try (FakeLogCapture execution = FakeLogCapture.atDebug(JobExecution.class);
        FakeLogCapture scheduler = FakeLogCapture.atDebug(JobScheduler.class)) {
      world.runWork(1);

      assertThat(Stream.concat(execution.events().stream(), scheduler.events().stream()))
          .isNotEmpty();
    }
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void everyOutcomeKindHasItsCaseHere() {
    assertThat(outcomes().map(Object::getClass))
        .containsExactlyInAnyOrder(JobOutcome.class.getPermittedSubclasses());
  }
}
