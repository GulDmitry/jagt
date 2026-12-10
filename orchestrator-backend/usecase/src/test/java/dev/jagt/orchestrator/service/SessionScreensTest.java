package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SessionScreensTest {

  @TempDir private Path root;

  private StateService state;
  private SessionScreens screens;
  private TaskState inProgress;
  private final TaskWindows taskWindows = mock(TaskWindows.class);
  private final WindowScreen windowScreen = mock(WindowScreen.class);
  private final AgentRuntime agentRuntime = mock(AgentRuntime.class);
  private final AgentRoles roles = mock(AgentRoles.class, RETURNS_DEEP_STUBS);

  @BeforeEach
  void readableConfigOverAnEmptyStateFile() throws Exception {
    state = stateService().withRoot(root).build();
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
    screens = wired.screens();
    when(taskWindows.sessionName(null)).thenReturn("jagt");
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
  }

  @Test
  void readsTasksScreenAsPlainTextWithoutItsColourCodes() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(windowScreen.screenOf("jagt", "ABC-1"))
        .thenReturn(java.util.Optional.of("\u001B[31m✗ two tests fail\u001B[0m\n\n"));

    assertThat(screens.screen("ABC-1")).contains("✗ two tests fail");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "\u001B[>4;1m✗ two tests fail\u001B[0m",
        "\u001B(B✗ two tests fail",
        "\u001B7✗ two tests fail\u001B8"
      })
  void stripsEveryTerminalControlSequenceFromScreen(String shown) {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(java.util.Optional.of(shown));

    assertThat(screens.screen("ABC-1")).contains("✗ two tests fail");
  }

  @Test
  void saysScreenThatCouldNotBeReadRatherThanThatNoWindowHoldsIt() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(windowScreen.screenOf("jagt", "ABC-1"))
        .thenThrow(new IllegalStateException("tmux capture-pane failed (exit 1)"));

    assertThatThrownBy(() -> screens.screen("ABC-1")).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void namesTheWindowOfTaskByItsIdWhateverNameItWasAskedBy() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    assertThat(screens.windowOf("a1"))
        .isEqualTo(new dev.jagt.orchestrator.service.session.SessionWindow("jagt", "ABC-1"));
  }

  @Test
  void namesTheTaskWindowInTheSessionOfItsOwnWhenViewModeIsTabPerTask() throws Exception {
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

    assertThat(screens.windowOf("TEST-1").session()).isEqualTo("jagt-TEST-1");
  }

  @Test
  void refusesToNameTheWindowOfTaskNobodyOwns() {
    assertThatThrownBy(() -> screens.windowOf("ABC-9")).isInstanceOf(Refusal.class);
  }

  @Test
  void answersTheWindowStateOfTheTasksOwnSession() {
    state.putTask("ABC-1", inProgress);
    when(windowScreen.taskWindowState("jagt", "ABC-1"))
        .thenReturn(WindowScreen.WindowState.DEAD_SHELL);

    assertThat(screens.windowState("ABC-1")).isEqualTo(WindowScreen.WindowState.DEAD_SHELL);
  }

  @Test
  void tellsWhatTheAgentPrintedLastBeforeItExited() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(windowScreen.exitTail("jagt", "ABC-1"))
        .thenReturn(Optional.of("Error: usage limit reached"));

    assertThat(screens.exitTail("ABC-1")).contains("Error: usage limit reached");
  }

  @Test
  void tellsWhyTheSessionWaitsAtPromptJagtNeverAnswers() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(windowScreen.screenOf("jagt", "ABC-1"))
        .thenReturn(Optional.of("Do you trust this folder?"));
    when(roles.screen().unansweredPrompt("Do you trust this folder?"))
        .thenReturn(Optional.of("a trust dialog"));

    assertThat(screens.unansweredPrompt("ABC-1")).contains("a trust dialog");
  }
}
