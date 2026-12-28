package dev.jagt.orchestrator.job.idlesession;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.Silence;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.git.WorktreeRemoval;
import dev.jagt.orchestrator.service.presence.SessionLedger;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;

class SessionEndingsTest {

  @TempDir private Path root;

  @Test
  void reapsTheWorktreeThenClosesTheWindowAndRecordsTheSessionEndedIdle() {
    StateService state = stateService().withRoot(root).build();
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING)
            .work(wb -> wb.session(Session.defaults().withMovedAt(7_000)))
            .build();
    state.putTask("ABC-42", task);
    IdleSessions idle = mock(IdleSessions.class);
    WorktreeRemoval removal = mock(WorktreeRemoval.class);
    AgentSessions sessions = mock(AgentSessions.class);

    when(idle.endable("ABC-42", task)).thenReturn(true);

    new SessionEndings(idle, new SessionLedger(state, new FakeClock()), removal, sessions)
        .endIfIdle("ABC-42", task);

    InOrder order = inOrder(removal, sessions);
    order.verify(removal).reap(Path.of("/wt"));
    order.verify(sessions).killWindows("ABC-42");
    Session after = state.task("ABC-42").orElseThrow().work().session();
    assertThat(Liveness.phase(after)).isEqualTo(SessionPhase.GONE);
    assertThat(after.halt()).extracting(Session.Halt::cause).isEqualTo(Liveness.IDLE_ENDED);
    assertThat(Silence.silent(state.task("ABC-42").orElseThrow())).isFalse();
  }

  @Test
  @Tag("scenario:runtime/a-session-ends-works-on-or-is-relayed")
  void reapsTheWorktreeOfEveryRepositoryWhereTheTaskHoldsSeveral() {
    StateService state = stateService().withRoot(root).build();
    TaskState task =
        TaskStateBuilder.of("api", "/wt-api", TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("api", "/wt-api"), TaskRepo.of("web", "/wt-web")))
            .build();
    state.putTask("ABC-42", task);
    IdleSessions idle = mock(IdleSessions.class);
    WorktreeRemoval removal = mock(WorktreeRemoval.class);
    when(idle.endable("ABC-42", task)).thenReturn(true);

    new SessionEndings(
            idle, new SessionLedger(state, new FakeClock()), removal, mock(AgentSessions.class))
        .endIfIdle("ABC-42", task);

    verify(removal).reap(Path.of("/wt-api"));
    verify(removal).reap(Path.of("/wt-web"));
  }

  @Test
  void leavesTheSessionWhereTheIdlePolicyRefuses() {
    StateService state = stateService().withRoot(root).build();
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    IdleSessions idle = mock(IdleSessions.class);
    WorktreeRemoval removal = mock(WorktreeRemoval.class);
    AgentSessions sessions = mock(AgentSessions.class);
    when(idle.endable("ABC-42", task)).thenReturn(false);

    new SessionEndings(idle, new SessionLedger(state, new FakeClock()), removal, sessions)
        .endIfIdle("ABC-42", task);

    verify(removal, never()).reap(any());
    verify(sessions, never()).killWindows(any());
  }

  @Test
  void survivesWindowThatCannotBeRead() {
    StateService state = stateService().withRoot(root).build();
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING).build();
    state.putTask("ABC-42", task);
    IdleSessions idle = mock(IdleSessions.class);
    AgentSessions sessions = mock(AgentSessions.class);
    when(idle.endable("ABC-42", task)).thenReturn(true);
    doThrow(new IllegalStateException("tmux unreadable")).when(sessions).killWindows("ABC-42");

    assertThatCode(() ->
            new SessionEndings(
                    idle,
                    new SessionLedger(state, new FakeClock()),
                    mock(WorktreeRemoval.class),
                    sessions)
                .endIfIdle("ABC-42", task))
        .doesNotThrowAnyException();
  }
}
