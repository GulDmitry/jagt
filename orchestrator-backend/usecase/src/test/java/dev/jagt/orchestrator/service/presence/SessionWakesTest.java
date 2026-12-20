package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.presence.TestSubscriptionUsageBuilder.subscriptionUsage;
import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.usage.UsageLimitWakes;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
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

class SessionWakesTest {

  private static final Instant STOPPED = Instant.parse("2026-10-19T10:00:00Z");
  private static final Instant RESET = Instant.parse("2026-10-19T15:00:00Z");

  @TempDir private Path dir;

  private StateService state;
  private Clock atStop;
  private SessionWakes wakesAtStop;
  private SessionWakes wakesAtReset;
  private UsageLimitWakes limitWakes;

  @BeforeEach
  void startsOneRunningTaskUnderTheTempState() {
    state = stateService().withRoot(dir).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    atStop = Clock.fixed(STOPPED, ZoneOffset.UTC);
    Clock atReset = Clock.fixed(RESET, ZoneOffset.UTC);
    wakesAtStop = new SessionWakes(state, new TurnMarks(state), atStop);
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
}
