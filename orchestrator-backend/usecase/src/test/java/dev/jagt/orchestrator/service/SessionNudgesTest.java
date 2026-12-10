package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SessionNudgesTest {

  @TempDir private Path root;

  private StateService state;
  private SessionNudges nudges;
  private TaskState inProgress;
  private TaskState idleInProgress;
  private final TaskWindows taskWindows = mock(TaskWindows.class);
  private final WindowScreen windowScreen = mock(WindowScreen.class);
  private final WindowInput windowInput = mock(WindowInput.class);
  private final AgentRuntime agentRuntime = mock(AgentRuntime.class);
  private final AgentRoles roles = mock(AgentRoles.class, RETURNS_DEEP_STUBS);

  @BeforeEach
  void wiresNudgesOverAnEmptyState() throws Exception {
    state = stateService().withRoot(root).build();
    var wired =
        sessionWorld()
            .withRoot(root)
            .build(
                state,
                taskWindows,
                windowScreen,
                windowInput,
                agentRuntime,
                roles,
                mock(WorktreeDiffs.class));
    nudges = wired.nudges();
    when(taskWindows.sessionName(null)).thenReturn("jagt");
    when(agentRuntime.models()).thenReturn(List.of("opus", "sonnet"));
    when(agentRuntime.displayName()).thenReturn("Claude");
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
    idleInProgress =
        inProgress.withWork(w ->
            w.withSession(
                Session.defaults()
                    .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 5_000, null))));
  }

  @Nested
  class WhenTheNudgeIsLeftUnsent {

    @Test
    void saysTheHumanIsComposingWhereTheWindowHoldsDraft() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("> where is the merge re"));
      when(roles.screen().holdsDraft("> where is the merge re")).thenReturn(true);

      assertThat(nudges.composing("ABC-1")).isTrue();
    }

    @Test
    void saysTheHumanIsNotComposingWhereTheWindowHoldsNoDraft() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(Optional.of("> "));

      assertThat(nudges.composing("ABC-1")).isFalse();
    }

    @Test
    void pressesEnterOnTheNudgeLeftUnsentInAnIdleSessionsInput() {
      state.putTask("ABC-1", inProgress);
      String idle = "❯ task_context.md changed — re-read it now and follow the new instructions.";
      when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(Optional.of(idle));
      when(roles.screen().draft(idle))
          .thenReturn(
              Optional.of(
                  "task_context.md changed — re-read it now and follow the new instructions."));
      when(windowInput.submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      assertThat(nudges.resubmitUnsentNudge("ABC-1")).isTrue();
      verify(windowInput).submitTaskWindow("jagt", "ABC-1");
    }

    @Test
    void pressesNothingOnTheHumansOwnDraft() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(Optional.of("screen"));
      when(roles.screen().draft("screen"))
          .thenReturn(Optional.of("where is the merge request for the nudge"));

      assertThat(nudges.resubmitUnsentNudge("ABC-1")).isFalse();
      verify(windowInput, never()).submitTaskWindow(anyString(), anyString());
    }

    @Test
    void pressesNothingWhileSessionsTurnIsRunning() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(Optional.of("screen"));
      when(roles.screen().working("screen")).thenReturn(true);
      when(roles.screen().draft("screen"))
          .thenReturn(
              Optional.of(
                  "task_context.md changed — re-read it now and follow the new instructions."));

      assertThat(nudges.resubmitUnsentNudge("ABC-1")).isFalse();
      verify(windowInput, never()).submitTaskWindow(anyString(), anyString());
    }

    @ParameterizedTest
    @CsvSource({
      "task_context.md changed — re-read it,true",
      "task_context.md changed — re-read i,false"
    })
    void takesAnInputAsTheNudgeOnlyWhenItIsAtLeastHalfOfIt(String draft, boolean pressed) {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(Optional.of("screen"));
      when(roles.screen().draft("screen")).thenReturn(Optional.of(draft));
      when(windowInput.submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      assertThat(nudges.resubmitUnsentNudge("ABC-1")).isEqualTo(pressed);
    }

    @Test
    void pressesNothingMoreWhereTheWindowRefusedTheEnter() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(Optional.of("screen"));
      when(roles.screen().draft("screen"))
          .thenReturn(
              Optional.of(
                  "task_context.md changed — re-read it now and follow the new instructions."));
      when(windowInput.submitTaskWindow("jagt", "ABC-1")).thenReturn(false);

      assertThat(nudges.resubmitUnsentNudge("ABC-1")).isFalse();
    }

    @Test
    void pressesNothingWhereTheScreenCannotBeRead() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.screenOf("jagt", "ABC-1"))
          .thenThrow(new IllegalStateException("capture-pane failed"));

      assertThat(nudges.resubmitUnsentNudge("ABC-1")).isFalse();
      verify(windowInput, never()).submitTaskWindow(anyString(), anyString());
    }
  }

  @Nested
  class WhenTheSessionIsCold {

    @ParameterizedTest
    @CsvSource({"true, true", "false, false"})
    void readsTaskColdOnlyWhenItsSessionIdledPastTheCacheLifetime(
        boolean pastLifetime, boolean cold) {
      state.putTask("ABC-1", idleInProgress);
      when(roles.transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
          .thenReturn(pastLifetime);

      assertThat(nudges.cold("ABC-1")).isEqualTo(cold);
    }

    @Test
    void startsFreshSessionInsteadOfPressingEnterOnTheNudgeOfSessionColdPastItsCacheLifetime() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
              .build()
              .withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000))));
      String idle = "❯ task_context.md changed — re-read it now and follow the new instructions.";
      when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(Optional.of(idle));
      when(roles.screen().draft(idle))
          .thenReturn(
              Optional.of(
                  "task_context.md changed — re-read it now and follow the new instructions."));
      when(roles.transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
          .thenReturn(true);

      boolean pressed = nudges.resubmitUnsentNudge("ABC-1");

      assertThat(pressed).isFalse();
      verify(windowInput, never()).submitTaskWindow(anyString(), anyString());
      verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
    }

    @Test
    void logWrittenAfterTheMomentReadsAsLoggedSince() throws Exception {
      Path log = Files.writeString(root.resolve("session.jsonl"), "{}\n");
      Files.setLastModifiedTime(log, FileTime.from(Instant.parse("2026-11-05T07:00:01Z")));
      state.putTask("ABC-1", inProgress);
      when(roles.transcript().sessionLogOf(root)).thenReturn(Optional.of(log));

      boolean logged = nudges.loggedSince("ABC-1", 1_793_862_000_000L);

      assertThat(logged).isTrue();
    }

    @Test
    void logLastWrittenBeforeTheMomentDoesNotReadAsLoggedSince() throws Exception {
      Path log = Files.writeString(root.resolve("session.jsonl"), "{}\n");
      Files.setLastModifiedTime(log, FileTime.from(Instant.parse("2026-11-05T06:59:59Z")));
      state.putTask("ABC-1", inProgress);
      when(roles.transcript().sessionLogOf(root)).thenReturn(Optional.of(log));

      boolean logged = nudges.loggedSince("ABC-1", 1_793_862_000_000L);

      assertThat(logged).isFalse();
    }
  }
}
