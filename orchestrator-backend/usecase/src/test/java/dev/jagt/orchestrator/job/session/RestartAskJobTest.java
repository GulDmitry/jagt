package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.job.TestTaskTurnsBuilder.taskTurns;
import static dev.jagt.orchestrator.job.session.TestRestartAskJobBuilder.restartAskJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.service.SessionNudges;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RestartAskJobTest {

  private final SessionNudges sessions = mock(SessionNudges.class);
  private final AgentPresence presence = mock(AgentPresence.class);
  private final StepRelay relay = mock(StepRelay.class);
  private final FakeJobFaults faults = new FakeJobFaults();

  @TempDir private Path root;

  private StateService state;
  private TaskTurns turns;
  private RestartAskJob job;

  @BeforeEach
  void restartedJagtWithOneTaskOnItsFirstTurn() {
    state = stateService().withRoot(root).build();
    turns = taskTurns().build(state, new FakeClock());
    job = restartAskJob().withRoot(root).build(sessions, presence, relay, new FakeClock(), faults);
    state.putTask("ABC-42", TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    turns.opened("ABC-42", "start", "digest", TaskStatus.IN_PROGRESS);
  }

  @Test
  void asksRunningSessionHoldingAnOpenTurnToRepeatItsReport() throws IOException {
    Files.writeString(root.resolve("alive"), "2026-11-05T07:00:00Z");
    turns.opened("ABC-42", "round-not-ready", "digest", TaskStatus.REVIEW_PENDING);
    when(presence.agentLive("ABC-42")).thenReturn(true);
    when(sessions.loggedSince("ABC-42", 1_793_862_000_000L)).thenReturn(true);
    job = restartAskJob().withRoot(root).build(sessions, presence, relay, new FakeClock(), faults);

    job.runOn(state.tasks());

    verify(relay)
        .say(
            "ABC-42",
            Step.RESTARTED,
            "jagt was restarted.",
            SessionStanding.of(state.task("ABC-42").orElseThrow()));
  }

  @Test
  void asksNothingOfTaskWhoseTurnIsNotTheSessions() {
    state.putTask("ABC-42", TaskState.builder("proj", "/wt", TaskStatus.REVIEW_PENDING).build());
    when(presence.agentLive("ABC-42")).thenReturn(true);

    job.runOn(state.tasks());

    verify(relay, never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void doesNotReviveSessionThatIsNotRunning() {
    when(presence.agentLive("ABC-42")).thenReturn(false);

    job.runOn(state.tasks());

    verify(relay, never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void doesNotTypeOverHumansDraft() {
    when(presence.agentLive("ABC-42")).thenReturn(true);
    when(sessions.composing("ABC-42")).thenReturn(true);

    job.runOn(state.tasks());

    verify(relay, never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void asksNothingOfSessionIdlePastItsCacheLifetime() {
    when(presence.agentLive("ABC-42")).thenReturn(true);
    when(sessions.cold("ABC-42")).thenReturn(true);

    job.runOn(state.tasks());

    verify(relay, never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void keepsAskingTheOtherTasksWhenOneCannotBeTold() throws IOException {
    Files.writeString(root.resolve("alive"), "2026-11-05T07:00:00Z");
    state.putTask("ABC-43", TaskState.builder("proj", "/wt2", TaskStatus.IN_PROGRESS).build());
    turns.opened("ABC-43", "start", "digest", TaskStatus.IN_PROGRESS);
    when(presence.agentLive(anyString())).thenReturn(true);
    when(sessions.loggedSince(anyString(), eq(1_793_862_000_000L))).thenReturn(true);
    job = restartAskJob().withRoot(root).build(sessions, presence, relay, new FakeClock(), faults);
    doThrow(new IllegalStateException("No session"))
        .when(relay)
        .say(
            "ABC-42",
            Step.RESTARTED,
            "jagt was restarted.",
            SessionStanding.of(state.task("ABC-42").orElseThrow()));

    job.runOn(state.tasks());

    verify(relay)
        .say(
            "ABC-43",
            Step.RESTARTED,
            "jagt was restarted.",
            SessionStanding.of(state.task("ABC-43").orElseThrow()));
    assertThat(faults.causes()).containsExactly("No session");
  }

  @Test
  void asksNothingOfSessionThatWroteNothingWhileJagtWasDown() throws IOException {
    Files.writeString(root.resolve("alive"), "2026-11-05T07:00:00Z");
    when(presence.agentLive("ABC-42")).thenReturn(true);
    when(sessions.loggedSince("ABC-42", 1_793_862_000_000L)).thenReturn(false);
    job = restartAskJob().withRoot(root).build(sessions, presence, relay, new FakeClock(), faults);

    job.runOn(state.tasks());

    verify(relay, never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void asksNobodyWhenJagtLeftNoAliveStamp() {
    when(presence.agentLive("ABC-42")).thenReturn(true);
    when(sessions.loggedSince(anyString(), anyLong())).thenReturn(true);

    job.runOn(state.tasks());

    verify(relay, never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void runsOnceAfterTheStartAndNotOnAnInterval() {
    assertThat(job.every()).isNull();
  }

  @Test
  void doesNotAskSessionWhoseWindowCouldNotBeRead() {
    when(presence.agentLive("ABC-42")).thenThrow(new AgentPresence.Unread("tmux timed out"));

    job.runOn(state.tasks());

    verify(relay, never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }
}
