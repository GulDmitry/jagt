package dev.jagt.orchestrator.service;

import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.plan.PartRun;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class PartRestartsTest {

  private static final Path WORKTREE = Path.of("/wt");
  private static final String CONTEXT = FreshReason.CONTEXT_LIMIT.cause();

  private final ConfigService config = mock(ConfigService.class, RETURNS_DEEP_STUBS);
  private final SessionRoles roles = mock(SessionRoles.class, RETURNS_DEEP_STUBS);
  private final AgentTranscript transcript = mock(AgentTranscript.class);
  private final PartFreshStarts budget = mock(PartFreshStarts.class);
  private final PartSessions sessions = mock(PartSessions.class);
  private final FakeClock clock = new FakeClock();
  private final PartRun first = PartRun.declared("p1", "proj", "the endpoint", List.of());
  private final PartRun second = PartRun.declared("p2", "proj", "the page", List.of());
  private TaskState task;
  private PartRestarts restarts;

  @BeforeEach
  void holdsTwoLivePartsOfOneWorktreeOverTheLimit() {
    task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withGate(g -> g.withParts(List.of(first, second)));
    when(config.load().agent().contextLimitOrDefault()).thenReturn(100_000);
    when(roles.of(task).transcript()).thenReturn(transcript);
    when(transcript.lastContextTokens(WORKTREE)).thenReturn(new Reading.Read<>(150_000L));
    when(transcript.lastSessionActivity(WORKTREE))
        .thenReturn(new Reading.Read<>(clock.millis() - 60_000));
    when(sessions.live(eq("ABC-42"), any())).thenReturn(true);
    when(sessions.worktreeOf(eq(task), any())).thenReturn(WORKTREE);
    when(budget.admit(eq("ABC-42"), anyString(), eq(CONTEXT)))
        .thenReturn(FreshStartBudget.Verdict.OPEN);
    restarts = new PartRestarts(config, roles, budget, sessions, clock);
  }

  @Test
  void startsOnlyOnePartPerWorktreeOverTheLimitPerPass() {
    restarts.restartPastLimit("ABC-42", task);

    verify(sessions).reopen("ABC-42", "p1");
    verify(sessions, never()).reopen("ABC-42", "p2");
  }

  @Test
  void leavesTheSessionBeAtOrUnderTheLimit() {
    when(transcript.lastContextTokens(WORKTREE)).thenReturn(new Reading.Read<>(100_000L));

    restarts.restartPastLimit("ABC-42", task);

    verify(sessions, never()).reopen(anyString(), anyString());
  }

  @Test
  void leavesWorkingSessionBeWhereItLoggedOneSecondAgo() {
    when(transcript.lastSessionActivity(WORKTREE))
        .thenReturn(new Reading.Read<>(clock.millis() - 1_000));

    restarts.restartPastLimit("ABC-42", task);

    verify(sessions, never()).reopen(anyString(), anyString());
  }

  @Test
  void leavesTheSessionBeWhereItLoggedExactlyThirtySecondsAgo() {
    when(transcript.lastSessionActivity(WORKTREE))
        .thenReturn(new Reading.Read<>(clock.millis() - 30_000));

    restarts.restartPastLimit("ABC-42", task);

    verify(sessions, never()).reopen(anyString(), anyString());
  }

  @Test
  void leavesTheSessionBeWhereItsRecordFailedToRead() {
    when(transcript.lastSessionActivity(WORKTREE))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    restarts.restartPastLimit("ABC-42", task);

    verify(sessions, never()).reopen(anyString(), anyString());
  }

  @Test
  void leavesTheSessionBeWhereItsContextFailedToRead() {
    when(transcript.lastContextTokens(WORKTREE))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    restarts.restartPastLimit("ABC-42", task);

    verify(sessions, never()).reopen(anyString(), anyString());
  }

  @Test
  void leavesTheSessionBeWhereItsRuntimeDatesNoActivity() {
    when(transcript.lastSessionActivity(WORKTREE)).thenReturn(new Reading.Gone<>());

    restarts.restartPastLimit("ABC-42", task);

    verify(sessions, never()).reopen(anyString(), anyString());
  }

  @Test
  void opensNoSessionWhereThePartIsCapped() {
    when(budget.admit("ABC-42", "p1", CONTEXT)).thenReturn(FreshStartBudget.Verdict.CAPPED);

    restarts.restartPastLimit("ABC-42", task);

    verify(sessions, never()).reopen(anyString(), anyString());
  }

  @Nested
  class WhichPartRestarts {

    @Test
    void startsNoSessionWhereTheContextLimitIsZero() {
      when(config.load().agent().contextLimitOrDefault()).thenReturn(0);

      restarts.restartPastLimit("ABC-42", task);

      verify(sessions, never()).reopen(anyString(), anyString());
    }

    @Test
    void startsTheLivePartWhereTheOtherPartOfTheWorktreeEnded() {
      TaskState ended = task.withGate(g -> g.withParts(List.of(first.withEnded(true), second)));
      when(roles.of(ended).transcript()).thenReturn(transcript);
      when(sessions.worktreeOf(eq(ended), any())).thenReturn(WORKTREE);

      restarts.restartPastLimit("ABC-42", ended);

      verify(sessions).reopen("ABC-42", "p2");
      verify(sessions, never()).reopen("ABC-42", "p1");
    }

    @Test
    void startsThePartOfTheWorktreeOverTheLimitNotThePartOfAnother() {
      when(sessions.worktreeOf(task, first)).thenReturn(Path.of("/other"));
      when(sessions.worktreeOf(task, second)).thenReturn(WORKTREE);

      restarts.restartPastLimit("ABC-42", task);

      verify(sessions).reopen("ABC-42", "p2");
      verify(sessions, never()).reopen("ABC-42", "p1");
    }

    @Test
    void startsTheLivePartWhereTheOtherPartOfTheWorktreeHoldsNoWindow() {
      when(sessions.live("ABC-42", first)).thenReturn(false);

      restarts.restartPastLimit("ABC-42", task);

      verify(sessions).reopen("ABC-42", "p2");
      verify(sessions, never()).reopen("ABC-42", "p1");
    }
  }
}
