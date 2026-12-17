package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RunEndTest {

  @ParameterizedTest
  @CsvSource({
    "JUDGE,false,false,IN_PROGRESS,false,60,true",
    "ACT,false,false,IN_PROGRESS,false,60,false",
    "ACT,false,false,IN_PROGRESS,false,600,true",
    "ACT,true,true,DEPLOY_CONFLICT,false,60,true",
    "JUDGE,false,false,IN_PROGRESS,false,1,false",
    "ACT,true,true,DEPLOY_CONFLICT,true,1,true",
    "JUDGE,true,false,DEPLOY_CONFLICT,false,1,true",
    "ACT,true,true,DEPLOY_CONFLICT,false,1,false",
    "ACT,false,false,DEPLOY_CONFLICT,true,1,false"
  })
  void runIsHeldOnlyOnceTheTimelineWasQuietLongEnoughOrTheConflictStepArrived(
      StandMode mode,
      boolean expectsConflict,
      boolean conflictStepComes,
      String status,
      boolean conflictRelayed,
      long quietSeconds,
      boolean expected) {
    Timeline timeline = mock(Timeline.class);
    LatestTask latest = mock(LatestTask.class);
    RelayTally relays = mock(RelayTally.class);
    when(timeline.latest()).thenReturn(latest);
    when(timeline.relays()).thenReturn(relays);
    when(latest.ownerIs("YOU")).thenReturn(true);
    when(latest.statusIs("DEPLOY_CONFLICT")).thenReturn("DEPLOY_CONFLICT".equals(status));
    when(relays.relayed("conflict")).thenReturn(conflictRelayed);
    when(timeline.stalledFor(Duration.ofSeconds(quietSeconds))).thenReturn(true);

    boolean held = new RunEnd(mode, expectsConflict, conflictStepComes).held(timeline, true);

    assertThat(held).isEqualTo(expected);
  }

  @Test
  void reachedRunWaitsForAnEventNotFiredYet() {
    Timeline timeline = mock(Timeline.class);

    boolean reached = new RunEnd(StandMode.ACT, false, false).reached(true, true, timeline);

    assertThat(reached).isFalse();
  }

  @Test
  void reachedRunStopsWaitingForAnEventAfterQuietMinute() {
    Timeline timeline = mock(Timeline.class);
    when(timeline.stalledFor(Duration.ofSeconds(60))).thenReturn(true);

    boolean reached = new RunEnd(StandMode.ACT, false, false).reached(true, true, timeline);

    assertThat(reached).isTrue();
  }

  @Test
  void reachedRunWithNoEventPendingEndsAtOnce() {
    Timeline timeline = mock(Timeline.class);

    boolean reached = new RunEnd(StandMode.ACT, false, false).reached(true, false, timeline);

    assertThat(reached).isTrue();
  }

  @Test
  void runEndsOnTheReviewerOnceTheSweepsWaitedAndNothingElseMovedForThreeSeconds() {
    Timeline timeline = mock(Timeline.class);
    when(timeline.stalledFor(Duration.ofSeconds(3))).thenReturn(true);

    boolean waiting = new RunEnd(StandMode.ACT, false, false).waitingReviewer(true, timeline);

    assertThat(waiting).isTrue();
  }

  @Test
  void runKeepsGoingWhileSomethingElseStillMovesBesideTheWaitingSweeps() {
    Timeline timeline = mock(Timeline.class);

    boolean waiting = new RunEnd(StandMode.ACT, false, false).waitingReviewer(true, timeline);

    assertThat(waiting).isFalse();
  }
}
