package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.testing.FakeClock;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RoundRecordTest {

  private final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  private final Generation readAt = new Generation(Generation.Kind.HEAD, "");
  private final StateService stateService = mock(StateService.class);
  private final RedCauses causes = mock(RedCauses.class);
  private final TaskState polling =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build();
  private final TaskState failing =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
          .build()
          .withChecks(c -> c.toBuilder().pipelineStatus("failed").build());
  private final ReviewFacts.Request approvedRequest =
      new ReviewFacts.Request(true, true, false, false, 0);
  private final ReviewFacts.Request openRequest =
      new ReviewFacts.Request(true, false, false, false, 0);
  private final ReviewFacts.Discussion noDiscussion =
      new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0);
  private final ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> stamped =
      ArgumentCaptor.captor();
  private final RoundRecord roundRecord = new RoundRecord(stateService, new FakeClock(), causes);

  @BeforeEach
  void theStateServiceHandsOutTheReducer() {
    when(stateService.reducer()).thenReturn(reducer);
  }

  @Nested
  class ChecksRecording {
    @Test
    void keepsTheReadsOwnWordsForWhyItCouldNotListTheChecks() {

      roundRecord.record(
          new RoundReading.Round(
              new TaskProject("ABC-1", "shop"),
              "http://mr/1",
              new ReviewFacts(
                  openRequest,
                  new ReviewFacts.Pipeline("unknown", "list_pipelines: 403 Forbidden", ""),
                  noDiscussion),
              dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
              "",
              readAt));

      verify(stateService).reduce(eq("ABC-1"), stamped.capture());
      assertThat(stamped.getValue().apply(reducer, polling).checks().checksUnread())
          .containsExactly(new ChecksUnread(1_792_749_600_000L, "list_pipelines: 403 Forbidden"));
    }

    @Test
    void keepsAnEarlierRoundsVerdictFlaggedWhenThisSweepCouldNotReadTheChecks() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(failing));

      roundRecord.record(
          new RoundReading.Round(
              new TaskProject("ABC-1", "shop"),
              "http://mr/1",
              new ReviewFacts(
                  openRequest, new ReviewFacts.Pipeline("unknown", "", ""), noDiscussion),
              dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
              "",
              readAt));

      verify(stateService).reduce(eq("ABC-1"), stamped.capture());
      TaskState after = stamped.getValue().apply(reducer, failing);
      assertThat(after.checks().pipelineStatus()).isEqualTo("failed");
      assertThat(after.checks().unread()).isTrue();
    }

    @Test
    void keepsWhatTheHostSaidAboutTheChecksOnTheTask() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(polling));

      roundRecord.record(
          new RoundReading.Round(
              new TaskProject("ABC-1", "shop"),
              "http://mr/1",
              new ReviewFacts(
                  openRequest, new ReviewFacts.Pipeline("SUCCEEDED", "", ""), noDiscussion),
              dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
              "",
              readAt));

      verify(stateService).reduce(eq("ABC-1"), stamped.capture());
      assertThat(stamped.getValue().apply(reducer, polling).checks().pipelineStatus())
          .isEqualTo("SUCCEEDED");
    }

    @Test
    void answersWhoseFaultFailedRunIsWhereTheChecksWereRead() {
      ReviewFacts facts =
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("failed", "unit-tests", "https://host.invalid/p/1"),
              noDiscussion);
      RedCauses.Verdict infrastructure =
          new RedCauses.Verdict(RedCause.INFRASTRUCTURE, true, "waiting");
      when(causes.judge(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  facts,
                  dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
                  "",
                  readAt),
              Pipeline.RED))
          .thenReturn(infrastructure);

      RoundRecord.Recorded answer =
          roundRecord.record(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  facts,
                  dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
                  "",
                  readAt));

      assertThat(answer.red()).isEqualTo(infrastructure);
    }

    @Test
    void writesOnlyTheChecksOfReadThatListedThemWithoutJudgingOrStopping() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(failing));

      roundRecord.recordListed(
          "ABC-1",
          new ReviewFacts(
              approvedRequest, new ReviewFacts.Pipeline("success", "", ""), noDiscussion),
          "",
          readAt);

      verify(stateService).reduce(eq("ABC-1"), stamped.capture());
      TaskState after = stamped.getValue().apply(reducer, failing);
      assertThat(after.checks().pipelineStatus()).isEqualTo("success");
      assertThat(after.round().approved()).isTrue();
      verifyNoInteractions(causes);
    }

    @Test
    void writesNothingForReadThatListedNoChecks() {
      roundRecord.recordListed(
          "ABC-1",
          new ReviewFacts(openRequest, new ReviewFacts.Pipeline("unknown", "", ""), noDiscussion),
          "",
          readAt);

      verifyNoInteractions(stateService, causes);
    }

    @Test
    void dropsTheChecksTheRoundListedWhereTheHeadMovedSinceTheReadBegan() {
      TaskState moved = failing.withChecks(c -> c.withHead("tip-2"));
      when(stateService.task("ABC-1")).thenReturn(Optional.of(moved));

      roundRecord.recordListed(
          "ABC-1",
          new ReviewFacts(
              approvedRequest, new ReviewFacts.Pipeline("success", "", ""), noDiscussion),
          "tip-1",
          readAt);

      verify(stateService).reduce(eq("ABC-1"), stamped.capture());
      assertThat(stamped.getValue().apply(reducer, moved)).isEqualTo(moved);
    }
  }

  @Nested
  class RequestAgeAndStamp {
    @Test
    void stampsWhetherTheRoundIsApprovedSoBothSurfacesCanShowItBesideTheRequest() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(polling));

      roundRecord.record(
          new RoundReading.Round(
              new TaskProject("ABC-1", "shop"),
              "http://mr/1",
              new ReviewFacts(
                  approvedRequest, new ReviewFacts.Pipeline("success", "", ""), noDiscussion),
              dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
              "",
              readAt));

      verify(stateService).reduce(eq("ABC-1"), stamped.capture());
      assertThat(stamped.getValue().apply(reducer, polling).round().approved()).isTrue();
    }

    @Test
    void keepsWhenTheHostSaysTheRequestWasOpened() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(polling));

      roundRecord.record(
          new RoundReading.Round(
              new TaskProject("ABC-1", "shop"),
              "http://mr/1",
              new ReviewFacts(
                  new ReviewFacts.Request(true, false, false, false, 1_700_000_000_000L),
                  new ReviewFacts.Pipeline("running", "", ""),
                  noDiscussion),
              dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
              "",
              readAt));

      verify(stateService).reduce(eq("ABC-1"), stamped.capture());
      assertThat(stamped.getValue().apply(reducer, polling).round().requestOpenedAt())
          .isEqualTo(1_700_000_000_000L);
    }

    @Test
    void leavesTheRequestsAgeAloneWhenTheReadCouldNotSayWhenItWasOpened() {
      when(stateService.task("ABC-1"))
          .thenReturn(
              Optional.of(
                  TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                      .round(rb -> rb.approved(false).requestOpenedAt(1_700_000_000_000L))
                      .build()
                      .withChecks(c ->
                          c.toBuilder().pipelineStatus("running").unresolvedThreads(0).build())));

      roundRecord.record(
          new RoundReading.Round(
              new TaskProject("ABC-1", "shop"),
              "http://mr/1",
              new ReviewFacts(
                  openRequest, new ReviewFacts.Pipeline("running", "", ""), noDiscussion),
              dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
              "",
              readAt));

      verify(stateService, never()).reduce(eq("ABC-1"), any());
    }

    @Test
    void keepsTheNewAgeOfTheRequestWhenNothingElseAboutTheRoundChanged() {
      when(stateService.task("ABC-1"))
          .thenReturn(
              Optional.of(
                  TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                      .round(rb -> rb.approved(false).requestOpenedAt(1_700_000_000_000L))
                      .build()
                      .withChecks(c -> c.toBuilder().pipelineStatus("running").build())));

      roundRecord.record(
          new RoundReading.Round(
              new TaskProject("ABC-1", "shop"),
              "http://mr/1",
              new ReviewFacts(
                  new ReviewFacts.Request(true, false, false, false, 1_700_000_500_000L),
                  new ReviewFacts.Pipeline("running", "", ""),
                  noDiscussion),
              dev.jagt.orchestrator.task.observe.RoundIds.forTree("t2"),
              "",
              readAt));

      verify(stateService).reduce(eq("ABC-1"), stamped.capture());
      assertThat(stamped.getValue().apply(reducer, polling).round().requestOpenedAt())
          .isEqualTo(1_700_000_500_000L);
    }
  }

  @Nested
  class ThreadsAndLinks {
    @Test
    void storesTheUnresolvedThreadsAwaitingEitherSide() {
      TaskState green =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withChecks(
                  c -> c.toBuilder().pipelineStatus("success").unresolvedThreads(0).build());
      when(stateService.task("ABC-1")).thenReturn(Optional.of(green));

      roundRecord.recordListed(
          "ABC-1",
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(
                  List.of("reviewer: rename it"), List.of("agent: done"), List.of(), 0)),
          "",
          readAt);

      verify(stateService).reduce(eq("ABC-1"), stamped.capture());
      assertThat(stamped.getValue().apply(reducer, green).checks().unresolvedThreads())
          .isEqualTo(2);
    }

    @Test
    void dropsTheThreadsTheRoundCountedWhereTheHeadMovedSinceTheReadBegan() {
      TaskState moved = polling.withChecks(c -> c.withHead("tip-2"));
      when(stateService.task("ABC-1")).thenReturn(Optional.of(moved));

      roundRecord.recordListed(
          "ABC-1",
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(List.of("reviewer: rename it"), List.of(), List.of(), 0)),
          "tip-1",
          readAt);

      verify(stateService).reduce(eq("ABC-1"), stamped.capture());
      assertThat(stamped.getValue().apply(reducer, moved).checks().unresolvedThreads()).isNull();
    }

    @Test
    void writesThePipelineLinkWhenOnlyItIsNew() {
      when(stateService.task("ABC-1"))
          .thenReturn(
              Optional.of(
                  TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                      .build()
                      .withChecks(c -> c.toBuilder().pipelineStatus("success").build())));

      roundRecord.recordListed(
          "ABC-1",
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("success", "", "https://host.invalid/p/9"),
              noDiscussion),
          "",
          readAt);

      verify(stateService).reduce(eq("ABC-1"), stamped.capture());
      assertThat(stamped.getValue().apply(reducer, polling).checks().pipelineUrl())
          .isEqualTo("https://host.invalid/p/9");
    }

    @Test
    void writesNothingWhenTheReadRepeatsWhatTheTaskHolds() {
      when(stateService.task("ABC-1"))
          .thenReturn(
              Optional.of(
                  TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                      .round(rb -> rb.approved(false))
                      .build()
                      .withChecks(c ->
                          c.toBuilder()
                              .pipelineStatus("success")
                              .pipelineUrl("https://host.invalid/p/9")
                              .unresolvedThreads(0)
                              .build())));

      roundRecord.recordListed(
          "ABC-1",
          new ReviewFacts(
              openRequest,
              new ReviewFacts.Pipeline("success", "", "https://host.invalid/p/9"),
              noDiscussion),
          "",
          readAt);

      verify(stateService, never()).reduce(any(), any());
    }

    @Test
    void answersStaleAndWritesAndJudgesNothingWhereTheHeadMovedSinceTheReadBegan() {
      when(stateService.task("ABC-1"))
          .thenReturn(Optional.of(failing.withChecks(c -> c.withHead("tip-2"))));

      RoundRecord.Recorded recorded =
          roundRecord.record(
              new RoundReading.Round(
                  new TaskProject("ABC-1", "shop"),
                  "http://mr/1",
                  new ReviewFacts(
                      openRequest, new ReviewFacts.Pipeline("failed", "", ""), noDiscussion),
                  dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"),
                  "tip-1",
                  readAt));

      assertThat(recorded.stale()).isTrue();
      verify(stateService, never()).reduce(any(), any());
      verifyNoInteractions(causes);
    }
  }
}
