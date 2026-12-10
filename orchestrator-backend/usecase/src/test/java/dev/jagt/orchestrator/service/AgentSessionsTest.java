package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AgentSessionsTest {

  @TempDir private Path root;

  private StateService state;
  private AgentSessions sessions;
  private TaskState reviewPending;
  private TaskState inProgress;
  private final TaskWindows taskWindows = mock(TaskWindows.class);
  private final WindowScreen windowScreen = mock(WindowScreen.class);
  private final AgentRuntime agentRuntime = mock(AgentRuntime.class);
  private final AgentRoles roles = mock(AgentRoles.class, RETURNS_DEEP_STUBS);

  @BeforeEach
  void wiresAgentSessionsOverAnEmptyState() throws Exception {
    state = stateService().withRoot(root).build();
    when(taskWindows.sessionName(null)).thenReturn("jagt");
    when(agentRuntime.models()).thenReturn(List.of("opus", "sonnet"));
    when(agentRuntime.displayName()).thenReturn("Claude");
    var wired =
        sessionWorld()
            .withRoot(root)
            .build(
                state,
                taskWindows,
                windowScreen,
                mock(WindowInput.class),
                agentRuntime,
                roles,
                mock(WorktreeDiffs.class));
    sessions = wired.sessions();
    reviewPending = TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build();
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
  }

  @Nested
  class WhenTabsAndTheViewerAreHandled {

    @Test
    void closesTheTerminalWindowOfTheTaskItWasGiven() {
      state.putTask(
          "TEST-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE).ticket(tb -> tb.alias("t1")).build());
      when(taskWindows.killTaskWindows("jagt", "TEST-1")).thenReturn(1);

      assertThat(sessions.closeTaskTab("TEST-1")).contains("Closed 1 tab(s) for TEST-1");
    }

    @Test
    void givesEachTaskItsOwnSessionWhenViewModeIsTabPerTask() throws Exception {
      state.putTask(
          "TEST-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE).ticket(tb -> tb.alias("t1")).build());
      Files.writeString(
          root.resolve("jagt.yml"),
          """
          orchestrator:
            projects: {}
            viewer:
              session: jagt
              viewMode: tab-per-task
          """);
      when(taskWindows.sessionName("jagt")).thenReturn("jagt");
      when(taskWindows.killTaskWindows("jagt-TEST-1", "TEST-1")).thenReturn(1);

      sessions.closeTaskTab("TEST-1");

      verify(taskWindows).killTaskWindows("jagt-TEST-1", "TEST-1");
    }

    @Test
    void refusesToCloseTheTabOfTaskNobodyOwns() {

      assertThatThrownBy(() -> sessions.closeTaskTab("ABC-9"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("ABC-9");
    }

    @Test
    void reEntersWhatTheDeadSessionKnewWhenFocusingTaskTheMachineRestartedUnder() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.MISSING);
      when(agentRuntime.displayName()).thenReturn("Claude");

      assertThat(sessions.focusTask("ABC-1").revivedAs()).isEqualTo("Claude");
      verify(taskWindows).reviveTaskWindow(anyString(), anyString(), eq("ABC-1"), any(), any());
    }

    @Test
    void refusesPressedFocusWithTheCauseWhereTheSessionsWindowsCannotBeListed() {
      state.putTask("ABC-1", inProgress);
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenThrow(
              new WindowsUnreadable("tmux list-windows jagt failed (exit 1): server timed out"));

      assertThatThrownBy(() -> sessions.focusTask("ABC-1"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("server timed out");
    }

    @Test
    void keepsTheAgentsViewerOpenAfterTheLastTaskByDefault() throws Exception {
      Files.writeString(
          root.resolve("jagt.yml"),
          "orchestrator:\n  projects: {}\n  viewer:\n    session: jagt\n");
      when(taskWindows.sessionName("jagt")).thenReturn("jagt");

      assertThat(sessions.viewerToClose()).isEmpty();
    }

    @Test
    void closesTheAgentsViewerAfterTheLastTaskWhenReservingItIsTurnedOff() throws Exception {
      Files.writeString(
          root.resolve("jagt.yml"),
          "orchestrator:\n  projects: {}\n  viewer:\n    session: jagt\n    keepViewer: false\n");
      when(taskWindows.sessionName("jagt")).thenReturn("jagt");

      assertThat(sessions.viewerToClose()).contains("jagt");
    }

    @Test
    void retiresWhatProvisioningWroteOutsideTheWorktreeThroughTheRuntime() {

      sessions.forgetWorktree(Path.of("/wt"));

      verify(roles.provisioning()).retireWorktree(Path.of("/wt"));
    }

    @Test
    void answersAnAdmissionWithWhatTheRuntimeSaidOfTheTasksWorktree() {
      state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
      when(roles.provisioning().admit(Path.of("/wt"), Path.of("/other")))
          .thenReturn(AgentProvisioning.Admission.GRANTED);

      assertThat(sessions.admit("ABC-1", Path.of("/other")))
          .isEqualTo(AgentProvisioning.Admission.GRANTED);
    }
  }

  @Nested
  class WhenTabIsOpened {

    @ParameterizedTest
    @CsvSource({
      "auto,''",
      "plan,'; it plans first, and the plan is approved on the board with approve-plan'"
    })
    void namesTheSessionAndTheModeOfTheTabItStarted(String mode, String suffix) {
      state.putTask("ABC-1", inProgress);
      when(agentRuntime.displayName()).thenReturn("Claude");

      String answer = sessions.openTaskTab("ABC-1", mode);

      assertThat(answer)
          .isEqualTo(
              "New Claude session started for ABC-1 in tab 'ABC-1' of session 'jagt' (worktree "
                  + root
                  + ")"
                  + suffix);
    }

    @Test
    void reopeningInPlanModeClosesThePlanGate() {
      state.putTask("ABC-1", inProgress);

      sessions.openTaskTab("ABC-1", "plan");

      assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.REQUIRED);
    }

    @ParameterizedTest
    @CsvSource({"VERIFYING", "REVIEW_PENDING", "DEPLOYED"})
    void refusesPlanModeWhereNoPlanCanComeFirstAndLeavesTheGateAndTheTabAlone(TaskStatus status) {
      state.putTask("ABC-1", TaskStateBuilder.of("proj", root.toString(), status).build());

      assertThatThrownBy(() -> sessions.openTaskTab("ABC-1", "plan"))
          .isInstanceOfSatisfying(
              Refusal.class, refusal -> assertThat(refusal.code()).isEqualTo(Refusal.Code.STATE));

      assertThat(state.task("ABC-1").orElseThrow().gate().planGate())
          .isNotEqualTo(PlanGate.REQUIRED);
      org.mockito.Mockito.verifyNoInteractions(taskWindows, windowScreen);
    }

    @Test
    void startsFreshSessionWhenHumanRestartsTheAgentInsteadOfReEnteringTheOldOne() {
      state.putTask("ABC-1", inProgress);
      when(agentRuntime.displayName()).thenReturn("Claude");

      assertThat(sessions.openTaskTab("ABC-1", "auto")).contains("New Claude session started");
      verify(taskWindows)
          .openTaskWindow(
              anyString(),
              anyString(),
              eq("ABC-1"),
              any(),
              any(),
              eq(LaunchMode.WORK),
              anyString());
      verify(taskWindows, never())
          .reviveTaskWindow(anyString(), anyString(), anyString(), any(), any());
    }
  }

  @Nested
  class WhichModelTheSessionStartsOn {

    @Test
    void startsTheFreshSessionOnTheModelTheNotesName() throws Exception {
      Files.writeString(root.resolve("task_notes.md"), "kept the retry\nnext-model: sonnet\n");
      state.putTask("ABC-1", reviewPending);

      sessions.openTaskTab("ABC-1", "auto");

      verify(taskWindows)
          .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "sonnet");
    }

    @Test
    void startsTheFreshSessionOnTheConfiguredModelWhenTheNotesNameNone() throws Exception {
      Files.writeString(
          root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n  agent:\n    model: sonnet\n");
      state.putTask("ABC-1", reviewPending);

      sessions.openTaskTab("ABC-1", "auto");

      verify(taskWindows)
          .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "sonnet");
    }

    @Test
    void startsTheFreshSessionOnTheNotesModelOverTheConfiguredOne() throws Exception {
      Files.writeString(
          root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n  agent:\n    model: sonnet\n");
      Files.writeString(root.resolve("task_notes.md"), "next-model: opus\n");
      state.putTask("ABC-1", reviewPending);

      sessions.openTaskTab("ABC-1", "auto");

      verify(taskWindows)
          .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "opus");
    }

    @Test
    void startsTheNextSessionBackOnTheConfiguredModelAfterTierUp() throws Exception {
      Files.writeString(
          root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n  agent:\n    model: sonnet\n");
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 1))));
      when(agentRuntime.models()).thenReturn(List.of("opus", "sonnet"));
      when(agentRuntime.tiers()).thenReturn(List.of("sonnet", "opus"));
      when(agentRuntime.displayName()).thenReturn("Claude");

      sessions.openTaskTab("ABC-1", "auto");

      verify(taskWindows)
          .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "sonnet");
      assertThat(
              java.util.Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().tier())
                  .raised())
          .isFalse();
    }

    @Test
    void recordsTheDefaultLadderOnStartedSessionAboveItsOwnModel() {
      state.putTask("ABC-1", reviewPending);
      when(agentRuntime.models()).thenReturn(List.of("opus", "sonnet"));
      when(agentRuntime.tiers()).thenReturn(List.of("sonnet", "opus"));
      when(agentRuntime.displayName()).thenReturn("Claude");

      sessions.openTaskTab("ABC-1", "auto");

      assertThat(
              java.util.Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().tier())
                  .models())
          .containsExactly("", "opus");
    }

    @Test
    void startsTheFreshSessionOnTheCliDefaultWhenNeitherNotesNorConfigNameModel() {
      state.putTask("ABC-1", reviewPending);

      sessions.openTaskTab("ABC-1", "auto");

      verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
    }

    @Test
    void startsTheFreshSessionOnTheDefaultModelWhenTheRuntimeCannotChoose() throws Exception {
      Files.writeString(root.resolve("task_notes.md"), "next-model: sonnet\n");
      state.putTask("ABC-1", reviewPending);
      when(agentRuntime.models()).thenReturn(List.of());
      when(agentRuntime.displayName()).thenReturn("Codex");

      sessions.openTaskTab("ABC-1", "auto");

      verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
    }
  }
}
