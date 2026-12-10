package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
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
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RelayDeliveryTest {

  @TempDir private Path root;

  private StateService state;
  private AgentSessions sessions;
  private SessionRelay relay;
  private TaskState inProgress;
  private final TaskWindows taskWindows = mock(TaskWindows.class);
  private final WindowScreen windowScreen = mock(WindowScreen.class);
  private final WindowInput windowInput = mock(WindowInput.class);
  private final AgentRuntime agentRuntime = mock(AgentRuntime.class);
  private final AgentRoles roles = mock(AgentRoles.class, RETURNS_DEEP_STUBS);

  @BeforeEach
  void wiresDeliveryOverAnEmptyState() throws Exception {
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
    sessions = wired.sessions();
    relay = wired.relay();
    when(taskWindows.sessionName(null)).thenReturn("jagt");
    when(agentRuntime.models()).thenReturn(List.of("opus", "sonnet"));
    when(agentRuntime.displayName()).thenReturn("Claude");
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
  }

  @Nested
  class WhenTheAgentIsNudged {

    @Test
    void nudgesAnAgentThatIsAlreadyRunningWhenNewInstructionsArrive() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowInput.nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString())).thenReturn(true);

      assertThat(relay.writeTaskContext("ABC-1", "new instructions")).contains("nudged");
    }

    @Test
    void pressesEnterAgainOnNudgeLeftUnsentAsTheSessionsTurnEnded() {
      state.putTask("ABC-1", inProgress);
      String left =
          """
          ────
          ❯ task_context.md changed — re-read it now and follow the
            new instructions.
          ────\
          """;
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowScreen.screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("❯ "))
          .thenReturn(Optional.of(left))
          .thenReturn(Optional.of("❯ "));
      when(roles.screen().draft(left))
          .thenReturn(Optional.of("task_context.md changed — re-read it now and follow the"));
      when(windowInput.nudgeTaskWindow(
              "jagt",
              "ABC-1",
              "task_context.md changed — re-read it now and follow the new instructions."))
          .thenReturn(true);
      when(windowInput.submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "probes failed");

      assertThat(answer).contains("nudged");
      verify(windowInput).submitTaskWindow("jagt", "ABC-1");
    }

    @Test
    void namesTheNudgeFailedWhenItNeverLeavesTheInput() {
      state.putTask("ABC-1", inProgress);
      String left = "❯ task_context.md changed — re-read it now and follow the new instructions.";
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowScreen.screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("❯ "))
          .thenReturn(Optional.of(left));
      when(roles.screen().draft(left))
          .thenReturn(
              Optional.of(
                  "task_context.md changed — re-read it now and follow the new instructions."));
      when(windowInput.nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString())).thenReturn(true);
      when(windowInput.submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "probes failed");

      assertThat(answer).contains("the nudge failed", "unsent");
      verify(windowInput, times(3)).submitTaskWindow("jagt", "ABC-1");
    }

    @Test
    void saysTheNudgeWasDeliveredWhenOnlyTheLastEnterSentIt() {
      state.putTask("ABC-1", inProgress);
      String left = "❯ " + AgentWindows.NUDGE;
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowScreen.screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("❯ "))
          .thenReturn(Optional.of(left))
          .thenReturn(Optional.of(left))
          .thenReturn(Optional.of(left))
          .thenReturn(Optional.of("❯ "));
      when(roles.screen().draft(left)).thenReturn(Optional.of(AgentWindows.NUDGE));
      when(windowInput.nudgeTaskWindow("jagt", "ABC-1", AgentWindows.NUDGE)).thenReturn(true);
      when(windowInput.submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "probes failed");

      assertThat(answer).contains("nudged");
      verify(windowInput, times(3)).submitTaskWindow("jagt", "ABC-1");
    }

    @Test
    void nudgesTheRunningConversationWhenItIsStillWithinItsCacheLifetime() {
      state.putTask(
          "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build());
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowInput.nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString())).thenReturn(true);

      relay.writeTaskContext("ABC-1", "Review round for http://mr/1.");

      verify(taskWindows, never())
          .openTaskWindow(
              anyString(),
              anyString(),
              anyString(),
              any(),
              any(),
              eq(LaunchMode.WORK),
              anyString());
    }

    @Test
    void reEntersTheSessionOfTaskWhoseWindowIsGoneRatherThanDroppingTheRelay() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.MISSING);

      assertThat(relay.writeTaskContext("ABC-1", "new instructions")).contains("re-entered");
      verify(taskWindows).reviveTaskWindow(anyString(), anyString(), eq("ABC-1"), any(), any());
    }

    @Test
    void nudgesTheSessionHumanJustRestartedRatherThanStartingItFreshAgain() {
      state.putTask(
          "ABC-1",
          inProgress.withWork(w ->
              w.withSession(
                  Session.defaults()
                      .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 5_000, null)))));
      when(agentRuntime.displayName()).thenReturn("Claude");
      when(roles.transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
          .thenReturn(true);
      sessions.openTaskTab("ABC-1", "auto");
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowInput.nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString())).thenReturn(true);

      relay.writeTaskContext("ABC-1", "new instructions");

      verify(windowInput).nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString());
      verify(taskWindows, times(1))
          .openTaskWindow(anyString(), anyString(), eq("ABC-1"), any(), any(), any(), anyString());
    }
  }

  @Nested
  class WhenTheHumanIsTyping {

    @Test
    void typesNoNudgeIntoDraftTheHumanIsComposing() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowScreen.screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("> where is the merge re"));
      when(roles.screen().holdsDraft("> where is the merge re")).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "new instructions");

      assertThat(answer).contains("the human is typing in the agent's window");
      verify(windowInput, after(1500).never())
          .nudgeTaskWindow(anyString(), anyString(), anyString());
    }

    @Test
    void sendsItsOwnUnsentNudgeInsteadOfWaitingForIt() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(Optional.of("> nudge"));
      when(roles.screen().holdsDraft("> nudge")).thenReturn(true);
      when(roles.screen().draft("> nudge")).thenReturn(Optional.of(AgentWindows.NUDGE));
      when(windowInput.submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "new instructions");

      assertThat(answer).doesNotContain("the human is typing");
      verify(windowInput).submitTaskWindow("jagt", "ABC-1");
    }

    @Test
    void nudgesOnceTheHumanHasSentTheirDraft() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowScreen.screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("> where is the merge re"))
          .thenReturn(Optional.of("> "));
      when(roles.screen().holdsDraft("> where is the merge re")).thenReturn(true);

      relay.writeTaskContext("ABC-1", "new instructions");

      verify(windowInput, timeout(5000)).nudgeTaskWindow("jagt", "ABC-1", AgentWindows.NUDGE);
    }

    @Test
    void nudgesAtOnceWhereTheScreenCannotBeReadSinceNoDraftIsKnown() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowScreen.screenOf("jagt", "ABC-1"))
          .thenThrow(new IllegalStateException("capture-pane failed"));
      when(windowInput.nudgeTaskWindow("jagt", "ABC-1", AgentWindows.NUDGE)).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "new instructions");

      assertThat(answer).contains("the agent was nudged");
    }

    @Test
    void nudgesNothingOnceTheWindowIsGoneWhileTheHumanWasTyping() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(
              WindowScreen.WindowState.AGENT_RUNNING,
              WindowScreen.WindowState.AGENT_RUNNING,
              WindowScreen.WindowState.MISSING);
      when(windowScreen.screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("> where is the merge re"))
          .thenReturn(Optional.of("> "));
      when(roles.screen().holdsDraft("> where is the merge re")).thenReturn(true);

      relay.writeTaskContext("ABC-1", "new instructions");

      verify(windowInput, after(2500).never())
          .nudgeTaskWindow(anyString(), anyString(), anyString());
    }

    @Test
    void pressesEnterAgainOnTheNudgeTypedOnceTheHumanSentTheirDraftAndItStayedUnsent() {
      state.putTask("ABC-1", inProgress);
      String draft = "> where is the merge re";
      String left = "❯ " + AgentWindows.NUDGE;
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowScreen.screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of(draft))
          .thenReturn(Optional.of("> "))
          .thenReturn(Optional.of(left))
          .thenReturn(Optional.of("> "));
      when(roles.screen().holdsDraft(draft)).thenReturn(true);
      when(roles.screen().draft(left)).thenReturn(Optional.of(AgentWindows.NUDGE));
      when(windowInput.nudgeTaskWindow("jagt", "ABC-1", AgentWindows.NUDGE)).thenReturn(true);
      when(windowInput.submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      relay.writeTaskContext("ABC-1", "new instructions");

      verify(windowInput, timeout(5000)).submitTaskWindow("jagt", "ABC-1");
    }
  }
}
