package dev.jagt.orchestrator.service.round;

import static dev.jagt.orchestrator.service.round.TestRoundRecordBuilder.roundRecord;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.Optional;
import java.util.function.BiFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RoundRecordChecksTest {

  private final StateService stateService = mock(StateService.class);
  private final RedCauses causes = mock(RedCauses.class);
  private final TestRoundRecordBuilder.Wired w = roundRecord().build(stateService, causes);
  private final ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> stamped =
      ArgumentCaptor.captor();

  @BeforeEach
  void theStateServiceHandsOutTheReducer() {
    when(stateService.reducer()).thenReturn(w.reducer());
  }

  @Test
  void keepsTheReadsOwnWordsForWhyItCouldNotListTheChecks() {

    w.roundRecord()
        .record(
            new RoundReading.Round(
                new TaskProject("ABC-1", "shop"),
                "http://mr/1",
                new ReviewFacts(
                    w.reads().open(),
                    new ReviewFacts.Pipeline("unknown", "list_pipelines: 403 Forbidden", ""),
                    w.reads().noDiscussion()),
                RoundIds.forTree("t1"),
                "",
                w.reads().readAt()));

    verify(stateService).reduce(eq("ABC-1"), stamped.capture());
    assertThat(stamped.getValue().apply(w.reducer(), w.polling()).checks().checksUnread())
        .containsExactly(new ChecksUnread(1_792_749_600_000L, "list_pipelines: 403 Forbidden"));
  }

  @Test
  void keepsAnEarlierRoundsVerdictFlaggedWhenThisSweepCouldNotReadTheChecks() {
    when(stateService.task("ABC-1")).thenReturn(Optional.of(w.failing()));

    w.roundRecord()
        .record(
            new RoundReading.Round(
                new TaskProject("ABC-1", "shop"),
                "http://mr/1",
                new ReviewFacts(
                    w.reads().open(),
                    new ReviewFacts.Pipeline("unknown", "", ""),
                    w.reads().noDiscussion()),
                RoundIds.forTree("t1"),
                "",
                w.reads().readAt()));

    verify(stateService).reduce(eq("ABC-1"), stamped.capture());
    TaskState after = stamped.getValue().apply(w.reducer(), w.failing());
    assertThat(after.checks().pipelineStatus()).isEqualTo("failed");
    assertThat(after.checks().unread()).isTrue();
  }

  @Test
  void keepsWhatTheHostSaidAboutTheChecksOnTheTask() {
    when(stateService.task("ABC-1")).thenReturn(Optional.of(w.polling()));

    w.roundRecord()
        .record(
            new RoundReading.Round(
                new TaskProject("ABC-1", "shop"),
                "http://mr/1",
                new ReviewFacts(
                    w.reads().open(),
                    new ReviewFacts.Pipeline("SUCCEEDED", "", ""),
                    w.reads().noDiscussion()),
                RoundIds.forTree("t1"),
                "",
                w.reads().readAt()));

    verify(stateService).reduce(eq("ABC-1"), stamped.capture());
    TaskState after = stamped.getValue().apply(w.reducer(), w.polling());
    assertThat(after.checks().pipelineStatus()).isEqualTo("SUCCEEDED");
  }

  @Test
  void answersWhoseFaultFailedRunIsWhereTheChecksWereRead() {
    ReviewFacts facts =
        new ReviewFacts(
            w.reads().open(),
            new ReviewFacts.Pipeline("failed", "unit-tests", "https://host.invalid/p/1"),
            w.reads().noDiscussion());
    RedCauses.Verdict infrastructure =
        new RedCauses.Verdict(RedCause.INFRASTRUCTURE, true, "waiting");
    when(causes.judge(
            new RoundReading.Round(
                new TaskProject("ABC-1", "shop"),
                "http://mr/1",
                facts,
                RoundIds.forTree("t1"),
                "",
                w.reads().readAt()),
            Pipeline.RED))
        .thenReturn(infrastructure);

    RoundRecord.Recorded answer =
        w.roundRecord()
            .record(
                new RoundReading.Round(
                    new TaskProject("ABC-1", "shop"),
                    "http://mr/1",
                    facts,
                    RoundIds.forTree("t1"),
                    "",
                    w.reads().readAt()));

    assertThat(answer.red()).isEqualTo(infrastructure);
  }

  @Test
  void writesOnlyTheChecksOfReadThatListedThemWithoutJudgingOrStopping() {
    when(stateService.task("ABC-1")).thenReturn(Optional.of(w.failing()));

    w.roundRecord()
        .recordListed(
            "ABC-1",
            new ReviewFacts(
                w.reads().approved(),
                new ReviewFacts.Pipeline("success", "", ""),
                w.reads().noDiscussion()),
            "",
            w.reads().readAt());

    verify(stateService).reduce(eq("ABC-1"), stamped.capture());
    TaskState after = stamped.getValue().apply(w.reducer(), w.failing());
    assertThat(after.checks().pipelineStatus()).isEqualTo("success");
    assertThat(after.round().approved()).isTrue();
    verifyNoInteractions(causes);
  }

  @Test
  void writesNothingForReadThatListedNoChecks() {
    w.roundRecord()
        .recordListed(
            "ABC-1",
            new ReviewFacts(
                w.reads().open(),
                new ReviewFacts.Pipeline("unknown", "", ""),
                w.reads().noDiscussion()),
            "",
            w.reads().readAt());

    verifyNoInteractions(stateService, causes);
  }

  @Test
  void dropsTheChecksTheRoundListedWhereTheHeadMovedSinceTheReadBegan() {
    TaskState moved = w.failing().withChecks(c -> c.withHead("tip-2"));
    when(stateService.task("ABC-1")).thenReturn(Optional.of(moved));

    w.roundRecord()
        .recordListed(
            "ABC-1",
            new ReviewFacts(
                w.reads().approved(),
                new ReviewFacts.Pipeline("success", "", ""),
                w.reads().noDiscussion()),
            "tip-1",
            w.reads().readAt());

    verify(stateService).reduce(eq("ABC-1"), stamped.capture());
    assertThat(stamped.getValue().apply(w.reducer(), moved)).isEqualTo(moved);
  }
}
