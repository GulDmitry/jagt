package dev.jagt.orchestrator.flow.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.task.session.Session;
import java.time.Duration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LivenessTest {

  private static final Session GONE =
      Session.defaults().withHalt(new Session.Halt(Session.Halt.Kind.GONE, 4_000, "boom"));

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
  void isWorkingOnceTheSessionHasMovedAndNoneBefore() {
    assertThat(Liveness.phase(Session.defaults().withMovedAt(1))).isEqualTo(SessionPhase.WORKING);
    assertThat(Liveness.phase(Session.defaults())).isEqualTo(SessionPhase.NONE);
  }

  @Test
  void isGoneOnlyWhereJagtFoundTheSessionEnded() {
    assertThat(Liveness.gone(GONE)).isTrue();
    assertThat(Liveness.gone(Session.defaults().withMovedAt(1))).isFalse();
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
      AgentTranscript runtime = mock(AgentTranscript.class);
      when(runtime.cacheExpires(Duration.ofHours(1))).thenReturn(true);
      Session signed = Session.defaults().withMovedAt(1_000);

      assertThat(Liveness.coldAt(signed, runtime, Duration.ofHours(1))).isEqualTo(3_601_000);
    }

    @Test
    @Tag("scenario:cold-prompts/a-question-waits-after-the-cache-went-cold")
    void wentColdWhenJagtEndedItForIdling() {
      AgentTranscript runtime = mock(AgentTranscript.class);
      when(runtime.cacheExpires(Duration.ofHours(1))).thenReturn(true);
      Session ended =
          Session.defaults()
              .withMovedAt(1_000)
              .withHalt(new Session.Halt(Session.Halt.Kind.GONE, 7_000, Liveness.IDLE_ENDED));

      assertThat(Liveness.coldAt(ended, runtime, Duration.ofHours(1))).isEqualTo(7_000);
    }

    @Test
    @Tag("scenario:cold-prompts/no-cache-line-without-a-human-move-or-a-lifetime")
    void neverGoesColdWhereNoCacheExpires() {
      AgentTranscript runtime = mock(AgentTranscript.class);
      when(runtime.cacheExpires(Duration.ofHours(1))).thenReturn(false);
      Session signed = Session.defaults().withMovedAt(1_000);

      assertThat(Liveness.coldAt(signed, runtime, Duration.ofHours(1))).isZero();
    }

    @Test
    @Tag("scenario:cold-prompts/no-cache-line-without-a-human-move-or-a-lifetime")
    void neverGoesColdWhereTheSessionSignedNothing() {
      AgentTranscript runtime = mock(AgentTranscript.class);
      when(runtime.cacheExpires(Duration.ofHours(1))).thenReturn(true);

      assertThat(Liveness.coldAt(Session.defaults(), runtime, Duration.ofHours(1))).isZero();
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
}
