package dev.jagt.orchestrator.service.round;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.review.DeployConfig;
import dev.jagt.orchestrator.config.review.ReviewingConfig;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RoundOutcomeTest {

  private final Generation readAt = new Generation(Generation.Kind.HEAD, "");
  private final RoundRecord roundRecord = mock(RoundRecord.class);
  private final RoundRelay relay = mock(RoundRelay.class);
  private final ConfigService config = mock(ConfigService.class);
  private final RoundOutcome outcome = new RoundOutcome(roundRecord, relay, config);

  @BeforeEach
  void theRoundRecordsNothingUnusual() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(roundRecord.record(any()))
        .thenReturn(new RoundRecord.Recorded(RedCauses.Verdict.CODE, false));
  }

  @Nested
  class RoundRecording {
    @Test
    void recordsTheRoundItJudges() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 0),
              new ReviewFacts.Pipeline("running", "", ""),
              new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));

      outcome.settle(
          new RoundReading.Round(
              new TaskProject("ABC-1", "shop"),
              "http://mr/1",
              facts,
              RoundIds.unread(Observation.Cause.FAILED),
              "",
              readAt));

      verify(roundRecord)
          .record(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  facts,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  readAt));
    }

    @Test
    void neitherRelaysNorStopsOnReadTakenBeforeTheTaskMovedOn() {
      when(roundRecord.record(any()))
          .thenReturn(new RoundRecord.Recorded(RedCauses.Verdict.CODE, true));

      var result =
          outcome.settle(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  new ReviewFacts(
                      new ReviewFacts.Request(true, true, false, false, 0),
                      new ReviewFacts.Pipeline("failed", "", ""),
                      new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  readAt));

      assertThat(result.kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.UNCHANGED);
      verifyNoInteractions(relay);
    }

    @ParameterizedTest
    @Tag("scenario:git/a-pushed-tip-by-url-or-unread")
    @CsvSource(
        delimiter = '|',
        value = {
          "false|c0ffee1|sweep ABC-1: checks success, nothing unresolved — reviewed; `deploy` or"
              + " `done`",
          "true|c0ffee1|sweep ABC-1: checks success, nothing unresolved — waiting for an approval;"
              + " `deploy` without one",
          "false|''|sweep ABC-1: checks success, nothing unresolved, pushed tip unread — reviewed;"
              + " `deploy` or `done`"
        })
    void marksGreenRoundReviewedWhileNobodyApprovedItAndNamesAnApprovalWaitOnlyWhereRequired(
        boolean requireApproval, String tip, String line) {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withReviewing(
                      new ReviewingConfig(
                          null, null, null, new DeployConfig(null, requireApproval))));

      var result =
          outcome.settle(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  new ReviewFacts(
                      new ReviewFacts.Request(true, false, false, false, 0),
                      new ReviewFacts.Pipeline("success", "", ""),
                      new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
                  RoundIds.unread(Observation.Cause.FAILED),
                  tip,
                  readAt));

      assertThat(result.kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.REVIEWED);
      assertThat(result.message()).isEqualTo(line);
    }

    @Test
    void leavesGreenThisSweepCouldNotReReadOutOfTheReviewedDecision() {
      var result =
          outcome.settle(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  new ReviewFacts(
                      new ReviewFacts.Request(true, false, false, false, 0),
                      new ReviewFacts.Pipeline("unknown", "", ""),
                      new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  readAt));

      assertThat(result.kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.PENDING);
    }
  }

  @Nested
  class ApprovalAndThreads {
    @Test
    void advancesToApprovedOnceHumanApprovedAndNoThreadIsLeftOpen() {
      var result =
          outcome.settle(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  new ReviewFacts(
                      new ReviewFacts.Request(true, true, false, false, 0),
                      new ReviewFacts.Pipeline("success", "", ""),
                      new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
                  RoundIds.unread(Observation.Cause.CAPPED),
                  "",
                  readAt));

      assertThat(result.kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.APPROVED);
    }

    @Test
    void neverAdvancesRoundWithThreadsLeftEvenWhenApproved() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, true, false, false, 0),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("coderabbit (a.kt:3): rename x"), List.of(), List.of(), 0));
      when(relay.relay(
              "ABC-1",
              RoundSource.REQUEST,
              "http://mr/1",
              facts,
              RoundIds.unread(Observation.Cause.FAILED),
              "success"))
          .thenReturn(
              new ReviewSweepService.SweepResult(
                  ReviewSweepService.SweepResult.Kind.RELAYED, "relayed"));

      var result =
          outcome.settle(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  facts,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  readAt));

      assertThat(result.kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.RELAYED);
    }

    @Test
    void waitsOnTheReviewerWhileTheAgentsDeclineIsTheNewestNoteReadTwice() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 0),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of(),
                  List.of(
                      """
                      http://mr/1#note_1
                      mia: Should this cache expire?
                      agent: No change: entries are immutable\
                      """),
                  List.of(),
                  0));
      outcome.settle(
          new RoundReading.Round(
              new TaskProject("ABC-1", "shop"),
              "http://mr/1",
              facts,
              RoundIds.unread(Observation.Cause.FAILED),
              "",
              readAt));

      var result =
          outcome.settle(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  facts,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  readAt));

      assertThat(result.kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.PENDING);
      assertThat(result.message()).contains("waiting on the reviewer");
      verifyNoInteractions(relay);
    }
  }

  @Nested
  class ChecksAndRetries {
    @Test
    void holdsTaskBackWhileItsChecksAreStillRunning() {
      var result =
          outcome.settle(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  new ReviewFacts(
                      new ReviewFacts.Request(true, false, false, false, 0),
                      new ReviewFacts.Pipeline("running", "", ""),
                      new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  readAt));

      assertThat(result.kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.PENDING);
      assertThat(result.message()).contains("checks running");
    }

    @Test
    void relaysRedRoundToTheSession() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 0),
              new ReviewFacts.Pipeline("failed", "", ""),
              new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));

      outcome.settle(
          new RoundReading.Round(
              new TaskProject("ABC-1", "shop"),
              "http://mr/1",
              facts,
              RoundIds.unread(Observation.Cause.FAILED),
              "",
              readAt));

      verify(relay)
          .relay(
              "ABC-1",
              RoundSource.REQUEST,
              "http://mr/1",
              facts,
              RoundIds.unread(Observation.Cause.FAILED),
              "failed");
    }

    @Test
    void pipelineWhoseRunnerWasKilledIsRetriedRatherThanHandedToTheSession() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 0),
              new ReviewFacts.Pipeline("failed", "unit-tests", "https://host.invalid/p/1"),
              new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
      when(roundRecord.record(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  facts,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  readAt)))
          .thenReturn(
              new RoundRecord.Recorded(
                  new RedCauses.Verdict(
                      RedCause.INFRASTRUCTURE,
                      true,
                      "runner_system_failure: unit-tests · retry 1/3 at 10:05 UTC"),
                  false));

      var result =
          outcome.settle(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  facts,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  readAt));

      assertThat(result.kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.PENDING);
      assertThat(result.message())
          .contains("retry armed (runner_system_failure: unit-tests · retry 1/3 at 10:05 UTC)");
      verifyNoInteractions(relay);
    }

    @Test
    void pipelineFailedOnInfrastructureStaysOutForReviewWithoutQuestion() {
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, false, false, false, 0),
              new ReviewFacts.Pipeline("failed", "unit-tests", "https://host.invalid/p/1"),
              new ReviewFacts.Discussion(List.of("mia: rename x"), List.of(), List.of("n1"), 0));
      ReviewFacts threadsOnly = facts.withoutChecks();
      when(roundRecord.record(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  facts,
                  RoundIds.unread(Observation.Cause.FAILED),
                  "",
                  readAt)))
          .thenReturn(
              new RoundRecord.Recorded(
                  new RedCauses.Verdict(
                      RedCause.INFRASTRUCTURE,
                      true,
                      "runner_system_failure: unit-tests · retry 1/3 at 10:05 UTC"),
                  false));

      outcome.settle(
          new RoundReading.Round(
              new TaskProject("ABC-1", "shop"),
              "http://mr/1",
              facts,
              RoundIds.unread(Observation.Cause.FAILED),
              "",
              readAt));

      verify(relay)
          .relay(
              "ABC-1",
              RoundSource.REQUEST,
              "http://mr/1",
              threadsOnly,
              RoundIds.unread(Observation.Cause.FAILED),
              "failed");
    }
  }
}
