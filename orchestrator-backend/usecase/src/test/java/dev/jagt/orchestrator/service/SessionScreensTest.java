package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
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
  private final SessionHostModel host = SessionHostModel.claude();

  @BeforeEach
  void readableConfigOverAnEmptyStateFile() throws Exception {
    state = stateService().withRoot(root).build();
    var wired = sessionWorld().withRoot(root).build(state, host);
    screens = wired.screens();
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
  }

  @Test
  void readsTasksScreenAsPlainTextWithoutItsColourCodes() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(host.screen().screenOf("jagt", "ABC-1"))
        .thenReturn(new Reading.Read<>("\u001B[31m✗ two tests fail\u001B[0m\n\n"));

    assertThat(screens.screen("ABC-1")).isEqualTo(new Reading.Read<>("✗ two tests fail"));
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
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>(shown));

    assertThat(screens.screen("ABC-1")).isEqualTo(new Reading.Read<>("✗ two tests fail"));
  }

  @Test
  void saysScreenThatCouldNotBeReadRatherThanThatNoWindowHoldsIt() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(host.screen().screenOf("jagt", "ABC-1"))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    assertThat(screens.screen("ABC-1"))
        .isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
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
    when(host.tasks().sessionName("jagt")).thenReturn("jagt");

    assertThat(screens.windowOf("TEST-1").session()).isEqualTo("jagt-TEST-1");
  }

  @Test
  void refusesToNameTheWindowOfTaskNobodyOwns() {
    assertThatThrownBy(() -> screens.windowOf("ABC-9")).isInstanceOf(Refusal.class);
  }

  @Test
  void answersTheWindowStateOfTheTasksOwnSession() {
    state.putTask("ABC-1", inProgress);
    when(host.screen().taskWindowState("jagt", "ABC-1"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));

    assertThat(screens.windowState("ABC-1"))
        .isEqualTo(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));
  }

  @Test
  void tellsWhatTheAgentPrintedLastBeforeItExited() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(host.screen().exitTail("jagt", "ABC-1"))
        .thenReturn(new Reading.Read<>("Error: usage limit reached"));

    assertThat(screens.exitTail("ABC-1"))
        .isEqualTo(new Reading.Read<>("Error: usage limit reached"));
  }

  @Test
  void tellsWhyTheSessionWaitsAtPromptJagtNeverAnswers() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(host.screen().screenOf("jagt", "ABC-1"))
        .thenReturn(new Reading.Read<>("Do you trust this folder?"));
    when(host.roles().screen().unansweredPrompt("Do you trust this folder?"))
        .thenReturn(Optional.of("a trust dialog"));

    assertThat(screens.unansweredPrompt("ABC-1")).isEqualTo(new Reading.Read<>("a trust dialog"));
  }
}
