package dev.jagt.orchestrator.flow.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.time.Duration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LivenessTest {

  private static final Session GONE =
      Session.defaults().withHalt(new Session.Halt(Session.Halt.Kind.GONE, 4_000, "boom"));

  @Nested
  class SilenceAndUp {
    @ParameterizedTest
    @CsvSource({
      "WORKING,true",
      "IDLE,true",
      "QUIET,true",
      "NONE,false",
      "FAILED,false",
      "GONE,false"
    })
    void anAgentSessionIsUpWhileItWorksIdlesOrIsQuiet(SessionPhase phase, boolean up) {
      assertThat(phase.live()).isEqualTo(up);
    }

    @Test
    void isSilentSinceTheEndWhereTheAgentIsExpectedToWork() {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.session(GONE))
              .build();

      assertThat(Liveness.silentSince(task)).isEqualTo(4_000);
      assertThat(Silence.silentBecause(task)).isEqualTo("the session ended: boom");
    }

    @Test
    void isNotSilentWhereTheStatusIdlesByDesign() {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING)
              .work(wb -> wb.session(GONE))
              .build();

      assertThat(Silence.silent(task)).isFalse();
    }

    @Test
    void isNotSilentWhileTheSessionWaitsOnDependencyItNamed() {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.report(AgentReport.WAIT))
              .work(wb -> wb.session(GONE))
              .build();

      assertThat(Silence.silent(task)).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"0, 0", "2000, 3000"})
    void isWakeableNotSilentWhereTurnEndedWithOrWithoutItsOwnReportAndProcessRuns(
        long workStartedAt, long reportedAt) {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb ->
                  wb.session(
                      Session.defaults()
                          .withWorkStartedAt(workStartedAt)
                          .withReportedAt(reportedAt)
                          .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 4_000, null))
                          .withQuietSince(5_000)
                          .withWindow(new Session.Window(Session.Window.State.RUNNING, 1, 0))))
              .build();

      assertThat(Liveness.silentSince(task)).isZero();
      assertThat(Liveness.wakeableSince(task)).isEqualTo(5_000);
    }

    @Test
    void isSilentAtOnceWhereProcessDoesNotRun() {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb ->
                  wb.session(
                      Session.defaults()
                          .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 4_000, null))
                          .withQuietSince(5_000)
                          .withWindow(new Session.Window(Session.Window.State.DEAD_SHELL, 1, 0))))
              .build();

      assertThat(Liveness.silentSince(task)).isEqualTo(5_000);
      assertThat(Liveness.wakeableSince(task)).isZero();
    }
  }

  @Nested
  class ColdState {
    @Test
    void isColdFromTheLaterOfItsHaltAndItsLastMove() {
      AgentTranscript runtime = mock(AgentTranscript.class);
      when(runtime.pastCacheLifetime(7_000, Duration.ofHours(1))).thenReturn(true);
      Session session =
          Session.defaults()
              .withMovedAt(7_000)
              .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 5_000, null));

      assertThat(Liveness.cold(session, runtime, Duration.ofHours(1))).isTrue();
    }

    @Test
    void isColdFromItsLastReadSignWhereNoHookEverStampedIt() {
      AgentTranscript runtime = mock(AgentTranscript.class);
      when(runtime.pastCacheLifetime(7_000, Duration.ofHours(1))).thenReturn(true);

      assertThat(
              Liveness.cold(Session.defaults().withQuietSince(7_000), runtime, Duration.ofHours(1)))
          .isTrue();
    }

    @Test
    void isColdWhileItsTurnIsOpenWhenItsLastSignIsPastTheCacheLifetime() {
      AgentTranscript runtime = mock(AgentTranscript.class);
      when(runtime.pastCacheLifetime(7_000, Duration.ofHours(1))).thenReturn(true);

      assertThat(Liveness.cold(Session.defaults().withMovedAt(7_000), runtime, Duration.ofHours(1)))
          .isTrue();
    }

    @Test
    void isColdWhenJagtEndedItForIdlingWithinTheCacheLifetime() {
      AgentTranscript runtime = mock(AgentTranscript.class);
      Session ended =
          Session.defaults()
              .withHalt(new Session.Halt(Session.Halt.Kind.GONE, 7_000, Liveness.IDLE_ENDED));

      assertThat(Liveness.cold(ended, runtime, Duration.ofHours(1))).isTrue();
    }

    @Test
    @Tag("scenario:cold-prompts/a-question-waits-while-the-session-is-warm")
    void goesColdAtTheLastSignPlusTheCacheLifetime() {
      Session signed = Session.defaults().withMovedAt(1_000);

      assertThat(Liveness.coldAt(signed, Duration.ofHours(1))).isEqualTo(3_601_000);
    }

    @Test
    @Tag("scenario:cold-prompts/a-question-waits-after-the-cache-went-cold")
    void wentColdWhenJagtEndedItForIdling() {
      Session ended =
          Session.defaults()
              .withMovedAt(1_000)
              .withHalt(new Session.Halt(Session.Halt.Kind.GONE, 7_000, Liveness.IDLE_ENDED));

      assertThat(Liveness.coldAt(ended, Duration.ofHours(1))).isEqualTo(7_000);
    }

    @Test
    @Tag("scenario:cold-prompts/no-cache-line-without-a-human-move-or-a-lifetime")
    void neverGoesColdWhereTheCacheLifetimeIsZero() {
      Session signed = Session.defaults().withMovedAt(1_000);

      assertThat(Liveness.coldAt(signed, Duration.ZERO)).isZero();
    }

    @Test
    @Tag("scenario:cold-prompts/no-cache-line-without-a-human-move-or-a-lifetime")
    void neverGoesColdWhereTheSessionSignedNothing() {
      assertThat(Liveness.coldAt(Session.defaults(), Duration.ofHours(1))).isZero();
    }

    @Test
    void isNotColdWhenItEndedForAnotherCauseWithinTheCacheLifetime() {
      AgentTranscript runtime = mock(AgentTranscript.class);

      assertThat(Liveness.cold(GONE, runtime, Duration.ofHours(1))).isFalse();
    }

    @Test
    void isNotColdWhenItHasSignedNothing() {
      AgentTranscript runtime = mock(AgentTranscript.class);
      when(runtime.pastCacheLifetime(anyLong(), any())).thenReturn(true);

      assertThat(Liveness.cold(Session.defaults(), runtime, Duration.ofHours(1))).isFalse();
    }
  }

  @Nested
  class TurnAndProcessNames {
    @Test
    void hasNoWordsForQuietSessionThatNeverSaidAnything() {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.session(Session.defaults().withQuietSince(3_000)))
              .build();

      assertThat(Liveness.silentSince(task)).isEqualTo(3_000);
      assertThat(Silence.silentBecause(task)).isNull();
    }

    @Test
    void namesFailedTurnWithItsCauseWhereOneWasGiven() {
      TaskState failed =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb ->
                  wb.session(
                      Session.defaults()
                          .withHalt(new Session.Halt(Session.Halt.Kind.FAILED, 4_000, "boom"))))
              .build();
      TaskState unexplained =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb ->
                  wb.session(
                      Session.defaults()
                          .withHalt(new Session.Halt(Session.Halt.Kind.FAILED, 4_000, null))))
              .build();

      assertThat(Silence.silentBecause(failed)).isEqualTo("its turn failed: boom");
      assertThat(Silence.silentBecause(unexplained)).isEqualTo("its turn failed");
    }

    @Test
    void namesAnEndedTurnAndWhetherItsProcessStillRuns() {
      Session.Halt idle = new Session.Halt(Session.Halt.Kind.IDLE, 4_000, null);
      TaskState stopped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.session(Session.defaults().withHalt(idle).withQuietSince(5_000)))
              .build();

      assertThat(Silence.silentBecause(stopped))
          .isEqualTo("its turn ended and nothing has moved since");
    }

    @Test
    void namesTheRunningProcessOfSessionQuietWithoutAnySign() {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb ->
                  wb.session(
                      Session.defaults()
                          .withQuietSince(3_000)
                          .withWindow(new Session.Window(Session.Window.State.RUNNING, 1, 0))))
              .build();

      assertThat(Silence.silentBecause(task)).isEqualTo("no sign of life, process running");
    }

    @Test
    void isWorkingOnceTheSessionHasMovedAndNoneBefore() {
      assertThat(Liveness.phase(Session.defaults().withMovedAt(1))).isEqualTo(SessionPhase.WORKING);
      assertThat(Liveness.phase(Session.defaults())).isEqualTo(SessionPhase.NONE);
    }

    @ParameterizedTest
    @CsvSource({
      "IDLE,5000,0,IDLE",
      "IDLE,5000,6000,QUIET",
      "FAILED,5000,6000,FAILED",
      "GONE,5000,6000,GONE"
    })
    void aHaltAndTheQuietAfterItGiveOnePhaseWhateverOrderTheyWereStored(
        Session.Halt.Kind kind, long haltAt, long quietSince, SessionPhase expected) {
      Session session =
          Session.defaults()
              .withMovedAt(1_000)
              .withHalt(new Session.Halt(kind, haltAt, null))
              .withQuietSince(quietSince);

      assertThat(Liveness.phase(session)).isEqualTo(expected);
      assertThat(Liveness.phase(session.withMovedAt(9_000))).isEqualTo(expected);
    }
  }
}
