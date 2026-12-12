package dev.jagt.orchestrator.job.deploy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.deploy.InfraRetries;
import dev.jagt.orchestrator.service.deploy.InfraRetryReads;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InfraRetryJobTest {

  private final InfraRetries retries = mock(InfraRetries.class);
  private final InfraRetryReads reads = mock(InfraRetryReads.class);
  private final CodeHost pipelines = mock(CodeHost.class);
  private final TaskStops stops = mock(TaskStops.class);
  private final FakeJobFaults faults = new FakeJobFaults();
  private final InfraRetryJob job = new InfraRetryJob(retries, reads, pipelines, stops, faults);
  private final InfraRetry armed =
      InfraRetry.armed(
          1_000, "shop", "https://host.invalid/p/1", "unit-tests", "runner_system_failure", 1, 3);

  private final Answer<List<FailedJob>> diedOnInfra =
      new Answer<>(
          Optional.of(List.of(new FailedJob("1", "unit-tests", "runner_system_failure", true))),
          TokenUsage.NONE);

  @BeforeEach
  void retryDueForTaskStillWaitingOnItsRedChecks() {
    when(retries.due()).thenReturn(Map.of("ABC-42", armed));
    when(reads.stillWaiting("ABC-42")).thenReturn(true);
    when(stops.moveDue("ABC-42")).thenReturn(true);
  }

  @Test
  void reRunsPipelineWhoseFailedJobsStillDiedOnInfrastructure() {
    when(pipelines.failedJobs("shop", "https://host.invalid/p/1")).thenReturn(diedOnInfra);
    when(pipelines.retryFailed("shop", "https://host.invalid/p/1"))
        .thenReturn(new Answer<>(Optional.of("pending"), TokenUsage.NONE));

    job.run();

    verify(retries).sent("ABC-42", armed);
  }

  @Test
  void dropsTheRetryWhenHumanAlreadyMovedTheChecksOnFromRed() {
    when(reads.stillWaiting("ABC-42")).thenReturn(false);

    job.run();

    verify(retries).clearArmed("ABC-42");
    verify(pipelines, never()).retryFailed("shop", "https://host.invalid/p/1");
  }

  @Test
  void dropsTheRetryOfTaskThatWasClosed() {
    when(reads.stillWaiting("ABC-42")).thenReturn(false);

    job.run();

    verify(retries).clearArmed("ABC-42");
    verify(pipelines, never()).retryFailed("shop", "https://host.invalid/p/1");
  }

  @Test
  void dropsTheRetryOfStoppedTask() {
    when(stops.moveDue("ABC-42")).thenReturn(false);

    job.run();

    verify(retries).clearArmed("ABC-42");
  }

  @Test
  void dropsTheRetryWhenTheHostNowSaysTheCodeFailed() {
    when(pipelines.failedJobs("shop", "https://host.invalid/p/1"))
        .thenReturn(
            new Answer<>(
                Optional.of(List.of(new FailedJob("1", "unit-tests", "script_failure", false))),
                TokenUsage.NONE));

    job.run();

    verify(retries).clearArmed("ABC-42");
    verify(pipelines, never()).retryFailed("shop", "https://host.invalid/p/1");
  }

  @Test
  void staysArmedAndStopsNoTaskWhileJagtCannotReachTheHost() {
    when(pipelines.failedJobs("shop", "https://host.invalid/p/1"))
        .thenReturn(
            Answer.unreached(
                new ReachLost(
                    "glab",
                    "git.example.invalid",
                    List.of("glab", "auth", "login"),
                    "glab not logged in")));

    job.run();

    verify(reads, never()).refused(anyString(), anyString());
    verify(retries, never()).clearArmed(anyString());
    verify(retries, never()).clearAll(anyString());
  }

  @Test
  void reportsAsItsJobsFailureRetryThatThrew() {
    when(pipelines.failedJobs("shop", "https://host.invalid/p/1"))
        .thenThrow(new PortFailure("glab crashed"));

    job.run();

    assertThat(faults.causes()).containsExactly("glab crashed");
  }

  @Test
  void stopsTheTaskWithTheHostsOwnWordsWhenItRefusesTheRetry() {
    when(pipelines.failedJobs("shop", "https://host.invalid/p/1")).thenReturn(diedOnInfra);
    when(pipelines.retryFailed("shop", "https://host.invalid/p/1"))
        .thenReturn(Answer.failed(TokenUsage.NONE, "glab exited 1: 403 Forbidden"));

    job.run();

    verify(reads).refused("ABC-42", "glab exited 1: 403 Forbidden");
    verify(retries, never()).sent("ABC-42", armed);
  }
}
