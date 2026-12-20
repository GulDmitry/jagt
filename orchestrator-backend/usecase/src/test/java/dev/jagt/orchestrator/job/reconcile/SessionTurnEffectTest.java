package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.SessionNudges;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.Untaken;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class SessionTurnEffectTest {

  private final StepRelay relay = mock(StepRelay.class);
  private final StepStanding stepStanding = mock(StepStanding.class);
  private final SessionActivity activity = mock(SessionActivity.class);
  private final SessionNudges sessions = mock(SessionNudges.class);

  @TempDir private Path root;

  @Test
  void untakenRoundPastItsCeilingRestartsTheIdleSessionOnceWithTheRound() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withRound(
                r -> r.withUntaken(new Untaken("1a2b3c4d5e6f", List.of(), "take the round"))));
    when(stepStanding.standing("ABC-42")).thenReturn(SessionStanding.ABSENT);

    new SessionTurnEffect(
            new SilentTurnRelay(relay, stepStanding, state), activity, sessions, state)
        .restart("ABC-42");

    verify(relay)
        .relay(
            "ABC-42",
            Step.SILENT,
            "a fresh session took over: your turn ended with no report. Take round 1a2b3c4d.",
            StepRelay.Delivery.UNDER_FRESH,
            SessionStanding.ABSENT);
  }

  static Stream<Arguments> notesAndRelays() {
    return Stream.of(
        arguments(
            "decided: keep v2\nNext: wire the retry\n",
            "your turn ended with no report. Your notes' next step: wire the retry",
            StepRelay.Delivery.CONTEXT),
        arguments(
            "  next: run the suite\nNext: ship\n",
            "your turn ended with no report. Your notes' next step: run the suite",
            StepRelay.Delivery.CONTEXT),
        arguments(
            "decided: keep v2\nNext:\n",
            "a fresh session took over: your turn ended with no report.",
            StepRelay.Delivery.UNDER_FRESH),
        arguments(
            "decided: keep v2\n",
            "a fresh session took over: your turn ended with no report.",
            StepRelay.Delivery.UNDER_FRESH));
  }

  @ParameterizedTest
  @MethodSource("notesAndRelays")
  void restartRelaysTheNotesNextStepOnTheRunningSessionElseTheFreshSession(
      String notes, String facts, StepRelay.Delivery delivery) throws Exception {
    StateService state = stateService().withRoot(root).build();
    Files.writeString(root.resolve("task_notes.md"), notes);
    state.putTask(
        "ABC-42", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(stepStanding.standing("ABC-42")).thenReturn(SessionStanding.ABSENT);

    new SessionTurnEffect(
            new SilentTurnRelay(relay, stepStanding, state), activity, sessions, state)
        .restart("ABC-42");

    verify(relay).relay("ABC-42", Step.SILENT, facts, delivery, SessionStanding.ABSENT);
  }

  @Test
  void secondSilenceStopsTheTaskNamingTheUntakenRound() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withRound(
                r -> r.withUntaken(new Untaken("1a2b3c4d5e6f", List.of(), "take the round"))));
    TaskStops stops = mock(TaskStops.class);
    ReconcileEffects effects =
        new ReconcileEffects(
            List.of(
                new SessionTurnEffect(
                    new SilentTurnRelay(relay, stepStanding, state), activity, sessions, state)),
            stops);

    effects.apply(
        "ABC-42",
        new Decision.Stop(
            new ProgressStep.SessionTurn(),
            new TaskStop(TaskStop.Trigger.SILENT, 5L, "session silent")),
        0);

    verify(stops)
        .stop("ABC-42", TaskStop.Trigger.SILENT, "session silent: review round 1a2b3c4d untaken");
  }

  static Stream<Arguments> retries() {
    return Stream.of(
        arguments(Session.Window.State.RUNNING, false, false, 1),
        arguments(Session.Window.State.RUNNING, true, false, 0),
        arguments(Session.Window.State.RUNNING, false, true, 0),
        arguments(Session.Window.State.DEAD_SHELL, false, false, 0));
  }

  @ParameterizedTest
  @MethodSource("retries")
  void retryNudgesOnlyRunningSessionWithNoDraftAndNoNudgeLeftUnsent(
      Session.Window.State window, boolean composing, boolean resubmitted, int nudges) {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.session(
                    Session.defaults()
                        .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 1_000, null))
                        .withQuietSince(2_000)
                        .withWindow(new Session.Window(window, 1, 0))))
            .build());
    when(activity.composing("ABC-42")).thenReturn(composing);
    when(sessions.resubmitUnsentNudge("ABC-42")).thenReturn(resubmitted);
    when(stepStanding.standing("ABC-42")).thenReturn(SessionStanding.ABSENT);

    new SessionTurnEffect(
            new SilentTurnRelay(relay, stepStanding, state), activity, sessions, state)
        .retry("ABC-42");

    verify(relay, times(nudges))
        .say("ABC-42", Step.SILENT, "your turn ended with no report.", SessionStanding.ABSENT);
  }
}
