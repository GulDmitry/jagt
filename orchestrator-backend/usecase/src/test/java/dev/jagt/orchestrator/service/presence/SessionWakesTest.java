package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.testing.TestCliDriverBuilder.cliDriver;
import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.usage.UsageLimitWakes;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SessionWakesTest {

  private static final Instant STOPPED = Instant.parse("2026-10-19T10:00:00Z");
  private static final Instant RESET = Instant.parse("2026-10-19T15:00:00Z");

  @TempDir private Path dir;

  private StateService state;
  private Checkers checkers;
  private Clock atStop;
  private Clock atReset;
  private SessionWakes wakesAtStop;
  private SessionWakes wakesAtReset;
  private UsageLimitWakes limitWakes;

  @BeforeEach
  void startsOneRunningTaskUnderTheTempState() {
    state = stateService().withRoot(dir).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    checkers = new Checkers(new TaskChart(Composition.builtIn()));
    atStop = Clock.fixed(STOPPED, ZoneOffset.UTC);
    atReset = Clock.fixed(RESET, ZoneOffset.UTC);
    wakesAtStop = new SessionWakes(state, new TurnMarks(state), atStop);
    wakesAtReset = new SessionWakes(state, new TurnMarks(state), atReset);
    SubscriptionUsage usage =
        () ->
            new SubscriptionUsage.Read(
                new SubscriptionUsage.Snapshot(
                    List.of(new SubscriptionUsage.Window("5h", 100, Optional.of(RESET))),
                    Optional.empty()));
    limitWakes =
        new UsageLimitWakes(
            new UsageLimits(Optional.of(usage)),
            UsageLimitsProperties.defaults().withWakeOnReset(true),
            wakesAtStop,
            atStop,
            sessionRoles().build());
  }

  @Nested
  class WakeTiming {
    @Test
    void wakesNothingBeforeTheWindowResets() {
      limitWakes.arm("ABC-42", state.task("ABC-42").orElseThrow());
      Clock beforeReset = Clock.fixed(RESET.minusSeconds(1), ZoneOffset.UTC);

      List<SessionWakes.Due> due =
          new SessionWakes(state, new TurnMarks(state), beforeReset).takeDue(_ -> false);

      assertThat(due).isEmpty();
    }

    @Test
    void wakesTheSessionOnceWhenTheWindowResets() {
      limitWakes.arm("ABC-42", state.task("ABC-42").orElseThrow());
      SessionWakes later = wakesAtReset;

      List<SessionWakes.Due> first = later.takeDue(_ -> false);
      List<SessionWakes.Due> second = later.takeDue(_ -> false);

      assertThat(first)
          .containsExactly(
              new SessionWakes.Due(
                  "ABC-42", Step.WAKE, new SessionStanding(TaskStatus.IN_PROGRESS, "NONE", 0, 0)));
      assertThat(second).isEmpty();
    }

    @Test
    void wakesAtTheLaterResetWhenTwoWindowsAreFull() {
      SubscriptionUsage usage =
          () ->
              new SubscriptionUsage.Read(
                  new SubscriptionUsage.Snapshot(
                      List.of(
                          new SubscriptionUsage.Window("5h", 100, Optional.of(RESET)),
                          new SubscriptionUsage.Window(
                              "week", 100, Optional.of(RESET.plusSeconds(86_400)))),
                      Optional.empty()));
      new UsageLimitWakes(
              new UsageLimits(Optional.of(usage)),
              UsageLimitsProperties.defaults().withWakeOnReset(true),
              wakesAtStop,
              atStop,
              sessionRoles().build())
          .arm("ABC-42", state.task("ABC-42").orElseThrow());

      List<SessionWakes.Due> atFirstReset = wakesAtReset.takeDue(_ -> false);

      assertThat(atFirstReset).isEmpty();
    }

    @Test
    void wakesWithTheStepItWasArmedFor() {
      wakesAtStop.arm("ABC-42", RESET, Step.WAIT_OVER);

      List<SessionWakes.Due> due = wakesAtReset.takeDue(_ -> false);

      assertThat(due)
          .containsExactly(
              new SessionWakes.Due(
                  "ABC-42",
                  Step.WAIT_OVER,
                  new SessionStanding(TaskStatus.IN_PROGRESS, "NONE", 0, 0)));
    }
  }

  @Nested
  class WakeDeferral {
    @Test
    void keepsDueWakePendingWhileTheHumanIsTypingAndSendsItOnceAfter() {
      limitWakes.arm("ABC-42", state.task("ABC-42").orElseThrow());
      SessionWakes later = wakesAtReset;

      List<SessionWakes.Due> whileTyping = later.takeDue(_ -> true);
      List<SessionWakes.Due> afterSending = later.takeDue(_ -> false);
      List<SessionWakes.Due> again = later.takeDue(_ -> false);

      assertThat(whileTyping).isEmpty();
      assertThat(afterSending)
          .containsExactly(
              new SessionWakes.Due(
                  "ABC-42", Step.WAKE, new SessionStanding(TaskStatus.IN_PROGRESS, "NONE", 0, 0)));
      assertThat(again).isEmpty();
    }

    @Test
    void keepsDueWakePendingWhileTheTaskIsPausedAndSendsItAfterTheLift() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.PAUSE, 1, "you paused it")))
              .build());
      wakesAtStop.arm("ABC-42", RESET, Step.WAIT_OVER);
      SessionWakes later = wakesAtReset;

      List<SessionWakes.Due> whilePaused = later.takeDue(_ -> false);
      state.updateTask("ABC-42", task -> task.lifted(2));
      List<SessionWakes.Due> afterLift = later.takeDue(_ -> false);

      assertThat(whilePaused).isEmpty();
      assertThat(afterLift).extracting(SessionWakes.Due::step).containsExactly(Step.WAIT_OVER);
    }

    @Test
    void doesNotWakeSessionTwiceAcrossRestart() {
      limitWakes.arm("ABC-42", state.task("ABC-42").orElseThrow());
      wakesAtReset.takeDue(_ -> false);
      Clock later = Clock.fixed(RESET.plusSeconds(60), ZoneOffset.UTC);
      StateService restarted = stateService().withRoot(dir).build();

      List<SessionWakes.Due> afterRestart =
          new SessionWakes(restarted, new TurnMarks(restarted), later).takeDue(_ -> false);

      assertThat(afterRestart).isEmpty();
    }

    @Test
    void keepsPendingWakeAcrossRestart() {
      limitWakes.arm("ABC-42", state.task("ABC-42").orElseThrow());
      StateService restarted = stateService().withRoot(dir).build();

      List<SessionWakes.Due> afterRestart =
          new SessionWakes(restarted, new TurnMarks(restarted), atReset).takeDue(_ -> false);

      assertThat(afterRestart)
          .containsExactly(
              new SessionWakes.Due(
                  "ABC-42", Step.WAKE, new SessionStanding(TaskStatus.IN_PROGRESS, "NONE", 0, 0)));
    }
  }

  @Nested
  class WakeArming {
    @ParameterizedTest
    @CsvSource({"99, true, true", "100, false, true", "100, true, false"})
    void armsNoWakeWhenNoWindowIsFullWithResetOrKeyIsOff(
        double percent, boolean resets, boolean keyOn) {
      SubscriptionUsage usage =
          () ->
              new SubscriptionUsage.Read(
                  new SubscriptionUsage.Snapshot(
                      List.of(
                          new SubscriptionUsage.Window(
                              "5h", percent, resets ? Optional.of(RESET) : Optional.empty())),
                      Optional.empty()));
      new UsageLimitWakes(
              new UsageLimits(Optional.of(usage)),
              UsageLimitsProperties.defaults().withWakeOnReset(keyOn),
              wakesAtStop,
              atStop,
              sessionRoles().build())
          .arm("ABC-42", state.task("ABC-42").orElseThrow());

      List<SessionWakes.Due> due = wakesAtReset.takeDue(_ -> false);

      assertThat(due).isEmpty();
    }

    @Test
    void armsTheWakeAtTheResetOfTheCliTheSessionRunsIn() {
      SubscriptionUsage claude =
          () ->
              new SubscriptionUsage.Read(
                  new SubscriptionUsage.Snapshot(
                      List.of(new SubscriptionUsage.Window("5h", 10, Optional.of(RESET))),
                      Optional.empty()));
      SubscriptionUsage codex =
          () ->
              new SubscriptionUsage.Read(
                  new SubscriptionUsage.Snapshot(
                      List.of(new SubscriptionUsage.Window("5h", 100, Optional.of(RESET))),
                      Optional.empty()));
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .build()
              .withWork(w -> w.withCli("codex")));
      new UsageLimitWakes(
              new UsageLimits(Optional.of(claude)),
              UsageLimitsProperties.defaults().withWakeOnReset(true),
              wakesAtStop,
              atStop,
              sessionRoles()
                  .withDrivers(List.of(cliDriver("codex").withUsage(Optional.of(codex)).build()))
                  .build())
          .arm("ABC-42", state.task("ABC-42").orElseThrow());

      List<SessionWakes.Due> due = wakesAtReset.takeDue(_ -> false);

      assertThat(due).hasSize(1);
    }

    @Test
    void dropsTheWakeWhenTheSessionMovesAgain() {
      limitWakes.arm("ABC-42", state.task("ABC-42").orElseThrow());
      SessionWakes later = wakesAtReset;

      later.cancel("ABC-42");

      assertThat(later.takeDue(_ -> false)).isEmpty();
    }

    @Test
    void dropsWakeOnceAnotherTurnOpenedAfterItWasArmed() {
      limitWakes.arm("ABC-42", state.task("ABC-42").orElseThrow());
      new TaskTurns(state, atStop, checkers)
          .opened("ABC-42", "context", "a1b2", TaskStatus.IN_PROGRESS);

      List<SessionWakes.Due> due = wakesAtReset.takeDue(_ -> false);

      assertThat(due).isEmpty();
    }
  }
}
