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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SessionPhaseTest {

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

      assertThat(SessionPhase.silentSince(task)).isEqualTo(4_000);
      assertThat(SessionPhase.silentBecause(task)).isEqualTo("the session ended: boom");
    }

    @Test
    void isNotSilentWhereTheStatusIdlesByDesign() {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING)
              .work(wb -> wb.session(GONE))
              .build();

      assertThat(SessionPhase.silent(task)).isFalse();
    }

    @Test
    void isNotSilentWhileTheSessionWaitsOnDependencyItNamed() {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.report(AgentReport.WAIT))
              .work(wb -> wb.session(GONE))
              .build();

      assertThat(SessionPhase.silent(task)).isFalse();
    }

    @Test
    void isWakeableNotSilentWhereTurnEndedWithNoReportAndProcessRuns() {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb ->
                  wb.session(
                      Session.defaults()
                          .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 4_000, null))
                          .withQuietSince(5_000)
                          .withWindow(new Session.Window(Session.Window.State.RUNNING, 1, 0))))
              .build();

      assertThat(SessionPhase.silentSince(task)).isZero();
      assertThat(SessionPhase.wakeableSince(task)).isEqualTo(5_000);
    }

    @Test
    void isSilentNotWakeableWhereTurnEndedAfterItsOwnReport() {
      TaskState task =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb ->
                  wb.session(
                      Session.defaults()
                          .withWorkStartedAt(2_000)
                          .withReportedAt(3_000)
                          .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 4_000, null))
                          .withQuietSince(5_000)
                          .withWindow(new Session.Window(Session.Window.State.RUNNING, 1, 0))))
              .build();

      assertThat(SessionPhase.silentSince(task)).isEqualTo(5_000);
      assertThat(SessionPhase.wakeableSince(task)).isZero();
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

      assertThat(SessionPhase.silentSince(task)).isEqualTo(5_000);
      assertThat(SessionPhase.wakeableSince(task)).isZero();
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

      assertThat(SessionPhase.cold(session, runtime, Duration.ofHours(1))).isTrue();
    }

    @Test
    void isColdFromItsLastReadSignWhereNoHookEverStampedIt() {
      AgentTranscript runtime = mock(AgentTranscript.class);
      when(runtime.pastCacheLifetime(7_000, Duration.ofHours(1))).thenReturn(true);

      assertThat(
              SessionPhase.cold(
                  Session.defaults().withQuietSince(7_000), runtime, Duration.ofHours(1)))
          .isTrue();
    }

    @Test
    void isColdWhileItsTurnIsOpenWhenItsLastSignIsPastTheCacheLifetime() {
      AgentTranscript runtime = mock(AgentTranscript.class);
      when(runtime.pastCacheLifetime(7_000, Duration.ofHours(1))).thenReturn(true);

      assertThat(
              SessionPhase.cold(
                  Session.defaults().withMovedAt(7_000), runtime, Duration.ofHours(1)))
          .isTrue();
    }

    @Test
    void isColdWhenJagtEndedItForIdlingWithinTheCacheLifetime() {
      AgentTranscript runtime = mock(AgentTranscript.class);
      Session ended =
          Session.defaults()
              .withHalt(new Session.Halt(Session.Halt.Kind.GONE, 7_000, SessionPhase.IDLE_ENDED));

      assertThat(SessionPhase.cold(ended, runtime, Duration.ofHours(1))).isTrue();
    }

    @Test
    void isNotColdWhenItEndedForAnotherCauseWithinTheCacheLifetime() {
      AgentTranscript runtime = mock(AgentTranscript.class);

      assertThat(SessionPhase.cold(GONE, runtime, Duration.ofHours(1))).isFalse();
    }

    @Test
    void isNotColdWhenItHasSignedNothing() {
      AgentTranscript runtime = mock(AgentTranscript.class);
      when(runtime.pastCacheLifetime(anyLong(), any())).thenReturn(true);

      assertThat(SessionPhase.cold(Session.defaults(), runtime, Duration.ofHours(1))).isFalse();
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

      assertThat(SessionPhase.silentSince(task)).isEqualTo(3_000);
      assertThat(SessionPhase.silentBecause(task)).isNull();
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

      assertThat(SessionPhase.silentBecause(failed)).isEqualTo("its turn failed: boom");
      assertThat(SessionPhase.silentBecause(unexplained)).isEqualTo("its turn failed");
    }

    @Test
    void namesAnEndedTurnAndWhetherItsProcessStillRuns() {
      Session.Halt idle = new Session.Halt(Session.Halt.Kind.IDLE, 4_000, null);
      TaskState stopped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.session(Session.defaults().withHalt(idle).withQuietSince(5_000)))
              .build();

      assertThat(SessionPhase.silentBecause(stopped))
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

      assertThat(SessionPhase.silentBecause(task)).isEqualTo("no sign of life, process running");
    }

    @Test
    void isWorkingOnceTheSessionHasMovedAndNoneBefore() {
      assertThat(SessionPhase.of(Session.defaults().withMovedAt(1)))
          .isEqualTo(SessionPhase.WORKING);
      assertThat(SessionPhase.of(Session.defaults())).isEqualTo(SessionPhase.NONE);
    }
  }
}
