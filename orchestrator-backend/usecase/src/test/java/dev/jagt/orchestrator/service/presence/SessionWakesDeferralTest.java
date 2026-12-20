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
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionWakesDeferralTest {

  private static final Instant STOPPED = Instant.parse("2026-10-19T10:00:00Z");
  private static final Instant RESET = Instant.parse("2026-10-19T15:00:00Z");

  @TempDir private Path dir;

  private StateService state;
  private Clock atReset;
  private SessionWakes wakesAtStop;
  private SessionWakes wakesAtReset;
  private UsageLimitWakes limitWakes;

  @BeforeEach
  void startsOneRunningTaskUnderTheTempState() {
    state = stateService().withRoot(dir).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    atReset = Clock.fixed(RESET, ZoneOffset.UTC);
    wakesAtReset = new SessionWakes(state, new TurnMarks(state), atReset);
    Clock atStop = Clock.fixed(STOPPED, ZoneOffset.UTC);
    wakesAtStop = new SessionWakes(state, new TurnMarks(state), atStop);
    SubscriptionUsage usage = subscriptionUsage().withReset(RESET).fullWindow();
    limitWakes =
        new UsageLimitWakes(
            new UsageLimits(Optional.of(usage)),
            UsageLimitsProperties.defaults().withWakeOnReset(true),
            wakesAtStop,
            atStop,
            sessionRoles().build());
  }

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
