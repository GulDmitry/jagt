package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class JobExecutionRepeatTest {

  private final JobSchedulerWorldModel world = JobSchedulerWorldModel.of();

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void theCauseIsWarnedAgainWhenTheRunBetweenRan() {
    world.startFaultingAround(JobOutcome.ran());
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      world.runWork(3);

      assertThat(log.events())
          .filteredOn(event -> event.getLevel().isGreaterOrEqual(Level.WARN))
          .hasSize(2);
    }
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void theCauseIsWarnedAgainWhenTheRunBetweenWasSkipped() {
    world.startFaultingAround(JobOutcome.skipped("a start waits on memory"));
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      world.runWork(3);

      assertThat(log.events())
          .filteredOn(event -> event.getLevel().isGreaterOrEqual(Level.WARN))
          .hasSize(2);
    }
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void theCauseIsWarnedAgainWhenTheRunBetweenFoundTheTaskGone() {
    world.startFaultingAround(JobOutcome.gone("ABC-42 folder removed by done"));
    try (FakeLogCapture log = new FakeLogCapture(JobScheduler.class)) {
      world.runWork(3);

      assertThat(log.events())
          .filteredOn(event -> event.getLevel().isGreaterOrEqual(Level.WARN))
          .hasSize(2);
    }
  }
}
