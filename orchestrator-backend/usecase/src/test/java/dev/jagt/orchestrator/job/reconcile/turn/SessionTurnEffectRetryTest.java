package dev.jagt.orchestrator.job.reconcile.turn;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.SessionNudges;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class SessionTurnEffectRetryTest {

  private final StepRelay relay = mock(StepRelay.class);
  private final StepStanding stepStanding = mock(StepStanding.class);
  private final SessionActivity activity = mock(SessionActivity.class);
  private final SessionNudges sessions = mock(SessionNudges.class);

  @TempDir private Path root;

  static Stream<Arguments> retries() {
    return Stream.of(
        arguments(Session.Window.State.RUNNING, false, false, 1, 200L, 500L),
        arguments(Session.Window.State.RUNNING, false, false, 1, 0L, 0L),
        arguments(Session.Window.State.RUNNING, true, false, 0, 0L, 0L),
        arguments(Session.Window.State.RUNNING, false, true, 0, 0L, 0L),
        arguments(Session.Window.State.DEAD_SHELL, false, false, 0, 0L, 0L));
  }

  @ParameterizedTest
  @MethodSource("retries")
  void retryNudgesOnlyRunningSessionWithNoDraftAndNoNudgeLeftUnsentWhateverItsReport(
      Session.Window.State window,
      boolean composing,
      boolean resubmitted,
      int nudges,
      long workStartedAt,
      long reportedAt) {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.session(
                    Session.defaults()
                        .withWorkStartedAt(workStartedAt)
                        .withReportedAt(reportedAt)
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
