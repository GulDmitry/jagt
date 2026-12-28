package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.deploy.InfraRetries;
import dev.jagt.orchestrator.service.deploy.InfraRetryReads;
import dev.jagt.orchestrator.service.round.RoundReading;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.observe.JobName;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class RedCausesTest {

  private final CodeHost pipelines = mock(CodeHost.class);
  private final InfraRetries retries = mock(InfraRetries.class);
  private final InfraRetryReads reads = mock(InfraRetryReads.class);
  private final RedCauses causes =
      new RedCauses(pipelines, retries, reads, InfraWaitProperties.defaults());
  private final ReviewFacts red =
      new ReviewFacts(
          new ReviewFacts.Request(true, false, false, false, 0),
          new ReviewFacts.Pipeline("failed", "unit-tests", "https://host.invalid/p/1"),
          new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));

  @Nested
  class WhereEveryFailedJobDiedOnInfrastructure {

    @BeforeEach
    void theHostReportsOneRunnerFailure() {
      when(reads.applies("ABC-42")).thenReturn(true);
      when(pipelines.failedJobs("shop", "https://host.invalid/p/1"))
          .thenReturn(
              new Reading.Read<>(
                  List.of(new FailedJob("1", "unit-tests", "runner_system_failure", true))));
    }

    @Test
    void waitsOutRunWhoseEveryFailedJobDiedOnInfrastructure() {
      when(retries.arm(
              new TaskProject("ABC-42", "shop"),
              "https://host.invalid/p/1",
              "unit-tests",
              "runner_system_failure"))
          .thenReturn(
              Optional.of(
                  InfraRetry.armed(
                      9_000,
                      "shop",
                      "https://host.invalid/p/1",
                      "unit-tests",
                      "runner_system_failure",
                      1,
                      3)));
      when(reads.reading("ABC-42"))
          .thenReturn("runner_system_failure: unit-tests · retry 1/3 at 10:05 UTC");

      RedCauses.Verdict verdict =
          causes.judge(
              new RoundReading.Round(
                  new TaskProject("ABC-42", "shop"),
                  "http://mr/1",
                  red,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  new Generation(Generation.Kind.HEAD, "")),
              Pipeline.RED);

      assertThat(verdict.cause()).isEqualTo(RedCause.INFRASTRUCTURE);
      assertThat(verdict.retryLeft()).isTrue();
      assertThat(verdict.waiting())
          .isEqualTo("runner_system_failure: unit-tests · retry 1/3 at 10:05 UTC");
    }
  }

  @Nested
  class FailingJobs {
    @Test
    void namesNoJobWhenTheHostCouldNotListThem() {
      when(pipelines.failedJobs("shop", "https://host.invalid/p/1"))
          .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

      List<JobName> failing =
          causes.failing(
              new RoundReading.Round(
                  new TaskProject("ABC-42", "shop"),
                  "http://mr/1",
                  red,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  new Generation(Generation.Kind.HEAD, "")));

      assertThat(failing).isEmpty();
    }

    @Test
    void namesEachFailedJobByNameInOrderWhereTheHostListedThem() {
      when(pipelines.failedJobs("shop", "https://host.invalid/p/1"))
          .thenReturn(
              new Reading.Read<>(
                  List.of(
                      new FailedJob("2", "unit-tests", "script_failure", false),
                      new FailedJob("3", "lint", "script_failure", false))));

      List<JobName> failing =
          causes.failing(
              new RoundReading.Round(
                  new TaskProject("ABC-42", "shop"),
                  "http://mr/1",
                  red,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  new Generation(Generation.Kind.HEAD, "")));

      assertThat(failing).containsExactly(new JobName("lint"), new JobName("unit-tests"));
    }
  }

  @Nested
  class RunHandover {
    @Test
    void handsRunToTheSessionWhenOneFailedJobFailedItsScript() {
      when(reads.applies("ABC-42")).thenReturn(true);
      when(pipelines.failedJobs("shop", "https://host.invalid/p/1"))
          .thenReturn(
              new Reading.Read<>(
                  List.of(
                      new FailedJob("1", "build", "runner_system_failure", true),
                      new FailedJob("2", "unit-tests", "script_failure", false))));

      RedCauses.Verdict verdict =
          causes.judge(
              new RoundReading.Round(
                  new TaskProject("ABC-42", "shop"),
                  "http://mr/1",
                  red,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  new Generation(Generation.Kind.HEAD, "")),
              Pipeline.RED);

      assertThat(verdict.cause()).isEqualTo(RedCause.CODE);
      verify(retries).clearAll("ABC-42");
      verify(retries, never()).arm(any(), any(), any(), any());
    }

    @Test
    void handsRunToTheSessionWhenItsFailedJobsCannotBeRead() {
      when(pipelines.failedJobs("shop", "https://host.invalid/p/1"))
          .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

      RedCauses.Verdict verdict =
          causes.judge(
              new RoundReading.Round(
                  new TaskProject("ABC-42", "shop"),
                  "http://mr/1",
                  red,
                  RoundIds.unread(Observation.Cause.CAPPED),
                  "",
                  new Generation(Generation.Kind.HEAD, "")),
              Pipeline.RED);

      assertThat(verdict.cause()).isEqualTo(RedCause.CODE);
      verify(retries, never()).arm(any(), any(), any(), any());
    }

    @Test
    void handsRunToTheSessionWhenTheReadGaveNoPipelineAddress() {
      ReviewFacts unaddressed =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 0),
              new ReviewFacts.Pipeline("failed", "unit-tests", ""),
              new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));

      RedCauses.Verdict verdict =
          causes.judge(
              new RoundReading.Round(
                  new TaskProject("ABC-42", "shop"),
                  "http://mr/1",
                  unaddressed,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  new Generation(Generation.Kind.HEAD, "")),
              Pipeline.RED);

      assertThat(verdict.cause()).isEqualTo(RedCause.CODE);
      verifyNoInteractions(pipelines);
    }

    @Test
    void handsDeployPipelineToTheSessionWhenFailedJobFailedItsScript() {
      when(pipelines.failedJobs("shop", "https://host.invalid/p/9"))
          .thenReturn(
              new Reading.Read<>(
                  List.of(new FailedJob("2", "static-analysis", "script_failure", false))));

      RedCauses.Verdict verdict =
          causes.judgeDeploy(new TaskProject("ABC-42", "shop"), "https://host.invalid/p/9");

      assertThat(verdict.cause()).isEqualTo(RedCause.CODE);
      assertThat(verdict.retryLeft()).isFalse();
    }
  }

  @Nested
  class RetryForgetting {
    @Test
    void forgetsEveryRetryOnceTheRunWentGreen() {
      when(reads.applies("ABC-42")).thenReturn(true);

      causes.judge(
          new RoundReading.Round(
              new TaskProject("ABC-42", "shop"),
              "http://mr/1",
              red,
              RoundIds.unread(Observation.Cause.FAILED),
              "",
              new Generation(Generation.Kind.HEAD, "")),
          Pipeline.GREEN);

      verify(retries).clearAll("ABC-42");
    }

    @Test
    void forgetsEveryRetryOnceTheDeployPipelineWentGreen() {
      causes.deployStands("ABC-42");

      verify(retries).clearAll("ABC-42");
    }

    @Test
    void forgetsOnlyTheArmedRetryWhileTheRunIsStillGoing() {
      when(reads.applies("ABC-42")).thenReturn(true);

      causes.judge(
          new RoundReading.Round(
              new TaskProject("ABC-42", "shop"),
              "http://mr/1",
              red,
              RoundIds.unread(Observation.Cause.FAILED),
              "",
              new Generation(Generation.Kind.HEAD, "")),
          Pipeline.RUNNING);

      verify(retries).clearArmed("ABC-42");
    }

    @Test
    void keepsTheRetriesOfDeployWhenTheReviewRequestOfTaskPastItsReviewReadsGreen() {
      when(reads.applies("ABC-42")).thenReturn(false);

      causes.judge(
          new RoundReading.Round(
              new TaskProject("ABC-42", "shop"),
              "http://mr/1",
              red,
              RoundIds.unread(Observation.Cause.FAILED),
              "",
              new Generation(Generation.Kind.HEAD, "")),
          Pipeline.GREEN);

      verify(retries, never()).clearArmed(any());
      verify(retries, never()).clearAll(any());
    }
  }

  @Nested
  class WaitAndRetryArming {
    @Test
    void asksNothingOfTheHostWhenNoWaitIsConfigured() {
      RedCauses off = new RedCauses(pipelines, retries, reads, new InfraWaitProperties(List.of()));

      RedCauses.Verdict verdict =
          off.judge(
              new RoundReading.Round(
                  new TaskProject("ABC-42", "shop"),
                  "http://mr/1",
                  red,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  new Generation(Generation.Kind.HEAD, "")),
              Pipeline.RED);

      assertThat(verdict.cause()).isEqualTo(RedCause.CODE);
      verifyNoInteractions(pipelines);
    }

    @Test
    void armsNoRetryAndSetsNoStopWhereTheTaskDoesNotWaitOnItsChecks() {
      when(reads.applies("ABC-42")).thenReturn(false);

      RedCauses.Verdict verdict =
          causes.judge(
              new RoundReading.Round(
                  new TaskProject("ABC-42", "shop"),
                  "http://mr/1",
                  red,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  new Generation(Generation.Kind.HEAD, "")),
              Pipeline.RED);

      assertThat(verdict.cause()).isEqualTo(RedCause.CODE);
      verifyNoInteractions(pipelines);
      verify(retries, never()).arm(any(), any(), any(), any());
    }

    @Test
    void waitsOutDeployPipelineWhoseEveryFailedJobDiedOnInfrastructure() {
      when(pipelines.failedJobs("shop", "https://host.invalid/p/9"))
          .thenReturn(
              new Reading.Read<>(
                  List.of(new FailedJob("1", "unit-tests", "runner_system_failure", true))));
      when(retries.arm(
              new TaskProject("ABC-42", "shop"),
              "https://host.invalid/p/9",
              "unit-tests",
              "runner_system_failure"))
          .thenReturn(
              Optional.of(
                  InfraRetry.armed(
                      9_000,
                      "shop",
                      "https://host.invalid/p/9",
                      "unit-tests",
                      "runner_system_failure",
                      1,
                      3)));

      RedCauses.Verdict verdict =
          causes.judgeDeploy(new TaskProject("ABC-42", "shop"), "https://host.invalid/p/9");

      assertThat(verdict.cause()).isEqualTo(RedCause.INFRASTRUCTURE);
      assertThat(verdict.retryLeft()).isTrue();
    }

    @Test
    void namesEachFailedJobOfDeployPipelineWithItsReason() {
      when(pipelines.failedJobs("shop", "https://host.invalid/p/9"))
          .thenReturn(
              new Reading.Read<>(
                  List.of(
                      new FailedJob("2", "verifyBuild", "script_failure", false),
                      new FailedJob("3", "lint", "", false))));

      RedCauses.Verdict verdict =
          causes.judgeDeploy(new TaskProject("ABC-42", "shop"), "https://host.invalid/p/9");

      assertThat(verdict.failed()).isEqualTo("verifyBuild (script_failure), lint");
    }
  }
}
