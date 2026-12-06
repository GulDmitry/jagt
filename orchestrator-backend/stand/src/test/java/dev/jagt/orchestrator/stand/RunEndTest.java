package dev.jagt.orchestrator.stand;

import static dev.jagt.orchestrator.stand.TestTimelineBuilder.timeline;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class RunEndTest {

  @Test
  void judgeRunIsHeldOnceTheTimelineWasQuietForMinuteWithNothingToPress() {
    Timeline timeline = timeline().withStalledFor(Duration.ofSeconds(60)).build();

    boolean held = new RunEnd(StandMode.JUDGE, false, false).held(timeline, true);

    assertThat(held).isTrue();
  }

  @Test
  void judgeRunIsNotHeldWhileTheTimelineStillMoves() {
    Timeline timeline = timeline().build();

    boolean held = new RunEnd(StandMode.JUDGE, false, false).held(timeline, true);

    assertThat(held).isFalse();
  }

  @Test
  void anActRunIsNotHeldOnNothingToPressBecauseTheMasterPressesOnYourTurn() {
    Timeline timeline = timeline().withStalledFor(Duration.ofSeconds(60)).build();

    boolean held = new RunEnd(StandMode.ACT, false, false).held(timeline, true);

    assertThat(held).isFalse();
  }

  @Test
  void anActRunIsHeldAfterTenMinutesWithoutChange() {
    Timeline timeline = timeline().withStalledFor(Duration.ofMinutes(10)).build();

    boolean held = new RunEnd(StandMode.ACT, false, false).held(timeline, true);

    assertThat(held).isTrue();
  }

  @Test
  void deployConflictRunIsHeldAsSoonAsTheConflictStepReachedTheSession() {
    Timeline timeline =
        timeline().withLastStatus("DEPLOY_CONFLICT").withConflictRelayed(true).build();

    boolean held = new RunEnd(StandMode.ACT, true, true).held(timeline, true);

    assertThat(held).isTrue();
  }

  @Test
  void deployConflictRunIsHeldAfterMinuteWithoutTheConflictStep() {
    Timeline timeline =
        timeline().withLastStatus("DEPLOY_CONFLICT").withStalledFor(Duration.ofSeconds(60)).build();

    boolean held = new RunEnd(StandMode.ACT, true, true).held(timeline, true);

    assertThat(held).isTrue();
  }

  @Test
  void deployConflictRunIsHeldAtOnceWhereNoConflictStepComes() {
    Timeline timeline = timeline().withLastStatus("DEPLOY_CONFLICT").build();

    boolean held = new RunEnd(StandMode.JUDGE, true, false).held(timeline, true);

    assertThat(held).isTrue();
  }

  @Test
  void deployConflictRunWaitsWhileTheConflictStepIsStillComing() {
    Timeline timeline = timeline().withLastStatus("DEPLOY_CONFLICT").build();

    boolean held = new RunEnd(StandMode.ACT, true, true).held(timeline, true);

    assertThat(held).isFalse();
  }

  @Test
  void reachedRunWaitsForAnEventNotFiredYet() {
    Timeline timeline = timeline().build();

    boolean reached = new RunEnd(StandMode.ACT, false, false).reached(true, true, timeline);

    assertThat(reached).isFalse();
  }

  @Test
  void reachedRunStopsWaitingForAnEventAfterQuietMinute() {
    Timeline timeline = timeline().withStalledFor(Duration.ofSeconds(60)).build();

    boolean reached = new RunEnd(StandMode.ACT, false, false).reached(true, true, timeline);

    assertThat(reached).isTrue();
  }

  @Test
  void reachedRunWithNoEventPendingEndsAtOnce() {
    Timeline timeline = timeline().build();

    boolean reached = new RunEnd(StandMode.ACT, false, false).reached(true, false, timeline);

    assertThat(reached).isTrue();
  }

  @Test
  void runEndsOnTheReviewerOnceTheSweepsWaitedAndNothingElseMovedForThreeSeconds() {
    Timeline timeline = timeline().withStalledFor(Duration.ofSeconds(3)).build();

    boolean waiting = new RunEnd(StandMode.ACT, false, false).waitingReviewer(true, timeline);

    assertThat(waiting).isTrue();
  }

  @Test
  void runKeepsGoingWhileSomethingElseStillMovesBesideTheWaitingSweeps() {
    Timeline timeline = timeline().build();

    boolean waiting = new RunEnd(StandMode.ACT, false, false).waitingReviewer(true, timeline);

    assertThat(waiting).isFalse();
  }

  @Test
  void deployConflictNoMutationExpectedIsNotHeldAtTheConflictRelay() {
    Timeline timeline =
        timeline().withLastStatus("DEPLOY_CONFLICT").withConflictRelayed(true).build();

    boolean held = new RunEnd(StandMode.ACT, false, false).held(timeline, true);

    assertThat(held).isFalse();
  }
}
