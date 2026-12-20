package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.presence.TestSubscriptionUsageBuilder.subscriptionUsage;
import static dev.jagt.orchestrator.testing.TestCliDriverBuilder.cliDriver;
import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.usage.UsageLimitWakes;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SessionWakesArmingTest {

  private static final Instant STOPPED = Instant.parse("2026-10-19T10:00:00Z");
  private static final Instant RESET = Instant.parse("2026-10-19T15:00:00Z");

  @TempDir private Path dir;

  private StateService state;
  private Checkers checkers;
  private Clock atStop;
  private SessionWakes wakesAtStop;
  private SessionWakes wakesAtReset;
  private UsageLimitWakes limitWakes;

  @BeforeEach
  void startsOneRunningTaskUnderTheTempState() {
    state = stateService().withRoot(dir).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    checkers = new Checkers(new TaskChart(Composition.builtIn()));
    atStop = Clock.fixed(STOPPED, ZoneOffset.UTC);
    wakesAtStop = new SessionWakes(state, new TurnMarks(state), atStop);
    Clock atReset = Clock.fixed(RESET, ZoneOffset.UTC);
    wakesAtReset = new SessionWakes(state, new TurnMarks(state), atReset);
    SubscriptionUsage usage = subscriptionUsage().withReset(RESET).fullWindow();
    limitWakes =
        new UsageLimitWakes(
            new UsageLimits(Optional.of(usage)),
            UsageLimitsProperties.defaults().withWakeOnReset(true),
            wakesAtStop,
            atStop,
            sessionRoles().build());
  }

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
