package dev.jagt.orchestrator.flow.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class SessionPhaseTest {

  @ParameterizedTest
  @EnumSource(SessionPhase.class)
  void workCallAndToolLeadToWorkingFromEveryPhase(SessionPhase from) {
    assertThat(from.after(SessionSign.WorkStarted.class)).contains(SessionPhase.WORKING);
    assertThat(from.after(SessionSign.Called.class)).contains(SessionPhase.WORKING);
    assertThat(from.after(SessionSign.ToolUsed.class)).contains(SessionPhase.WORKING);
  }

  @ParameterizedTest
  @EnumSource(SessionPhase.class)
  void reportAndLogNameKeepThePhase(SessionPhase from) {
    assertThat(from.after(SessionSign.Reported.class)).contains(from);
    assertThat(from.after(SessionSign.LogNamed.class)).contains(from);
  }

  @ParameterizedTest
  @EnumSource(SessionPhase.class)
  void endLeadsToGoneAndRestartToIdleFromEveryPhase(SessionPhase from) {
    assertThat(from.after(SessionSign.Ended.class)).contains(SessionPhase.GONE);
    assertThat(from.after(SessionSign.Restarted.class)).contains(SessionPhase.IDLE);
  }

  @ParameterizedTest
  @EnumSource(
      value = SessionPhase.class,
      names = {"NONE", "WORKING", "IDLE", "QUIET"})
  void turnEndsToIdleOrFailsWhereTheTurnWasOpen(SessionPhase from) {
    assertThat(from.after(SessionSign.TurnEnded.class)).contains(SessionPhase.IDLE);
    assertThat(from.after(SessionSign.TurnFailed.class)).contains(SessionPhase.FAILED);
  }

  @ParameterizedTest
  @EnumSource(
      value = SessionPhase.class,
      names = {"FAILED", "GONE"})
  void turnEndedHasNoEdgeFromFailedOrGoneSession(SessionPhase from) {
    assertThat(from.after(SessionSign.TurnEnded.class)).isEmpty();
  }

  @Test
  void turnFailedHasNoEdgeFromGoneSessionAndKeepsFailedOne() {
    assertThat(SessionPhase.GONE.after(SessionSign.TurnFailed.class)).isEmpty();
    assertThat(SessionPhase.FAILED.after(SessionSign.TurnFailed.class))
        .contains(SessionPhase.FAILED);
  }

  @Test
  void signWithNoEdgeInTheChartIsNamed() {
    assertThatThrownBy(() -> SessionPhase.NONE.after(SessionSign.Asked.class))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @ParameterizedTest
  @CsvSource({
    "NONE,false,QUIET",
    "WORKING,false,QUIET",
    "IDLE,false,QUIET",
    "QUIET,false,QUIET",
    "FAILED,false,FAILED",
    "GONE,false,GONE",
    "NONE,true,GONE",
    "FAILED,true,GONE"
  })
  void readGoesQuietOnceTurnEndedAndGoneWhereNoProcessRuns(
      SessionPhase from, boolean processGone, SessionPhase expected) {
    assertThat(from.afterRead(processGone)).isEqualTo(expected);
  }

  @Test
  void sessionThatSignedNothingIsNone() {
    assertThat(SessionPhase.initial()).isEqualTo(SessionPhase.NONE);
  }
}
