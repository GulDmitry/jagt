package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SessionTypingRunAndKeyTest {

  @TempDir private Path root;

  private StateService state;
  private SessionTyping typing;
  private TaskState inProgress;
  private final SessionHostModel host = SessionHostModel.claude();

  @BeforeEach
  void wiresTypingOverAnEmptyState() throws Exception {
    state = stateService().withRoot(root).build();
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
    var wired = sessionWorld().withRoot(root).build(state, host);
    typing = wired.typing();
  }

  @Test
  void typesLineBehindTheShellEscapeIntoTheRunningSession() {
    state.putTask("ABC-1", inProgress);
    host.agentRunning("jagt", "ABC-1");
    when(host.roles().launch().shellEscape()).thenReturn(Optional.of("!"));
    when(host.input().nudgeTaskWindow("jagt", "ABC-1", "!ls -la")).thenReturn(true);
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("> "));

    String answer = typing.run("ABC-1", "ls -la");

    assertThat(answer).isEqualTo("Run in the agent's window.");
    verify(host.input()).nudgeTaskWindow("jagt", "ABC-1", "!ls -la");
  }

  @Test
  void typesLineBehindTheShellEscapeIntoColdSessionInsteadOfRelayingItAsWords() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000))));
    host.agentRunning("jagt", "ABC-1");
    when(host.roles().transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
        .thenReturn(true);
    when(host.roles().launch().shellEscape()).thenReturn(Optional.of("!"));
    when(host.input().nudgeTaskWindow("jagt", "ABC-1", "!ls")).thenReturn(true);
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("> "));

    typing.run("ABC-1", "ls");

    verify(host.input()).nudgeTaskWindow("jagt", "ABC-1", "!ls");
    verify(host.tasks(), never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
    assertThat(root.resolve("task_context.md")).doesNotExist();
  }

  @Test
  void refusesToRunLineWhereTheRuntimeHasNoShellEscape() {
    state.putTask("ABC-1", inProgress);
    when(host.roles().launch().shellEscape()).thenReturn(Optional.empty());

    assertThatThrownBy(() -> typing.run("ABC-1", "ls")).isInstanceOf(Refusal.class);
    verify(host.input(), never()).nudgeTaskWindow(anyString(), anyString(), anyString());
  }

  @Test
  void logsThatLineRanAndItsLengthNeverTheLine() {
    state.putTask("ABC-1", inProgress);
    host.agentRunning("jagt", "ABC-1");
    when(host.roles().launch().shellEscape()).thenReturn(Optional.of("!"));
    when(host.input().nudgeTaskWindow("jagt", "ABC-1", "!echo hunter2")).thenReturn(true);
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("> "));
    try (FakeLogCapture log = new FakeLogCapture(SessionTyping.class)) {

      typing.run("ABC-1", "echo hunter2");

      assertThat(log.events())
          .filteredOn(event -> "line run in agent".equals(event.getMessage()))
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getKeyValuePairs())
                .extracting(pair -> pair.key + "=" + pair.value)
                .contains("chars=12");
            assertThat(event.getFormattedMessage() + event.getKeyValuePairs())
                .doesNotContain("hunter2");
          });
    }
  }

  @Test
  void pressesKeyInTheWindowOfRunningAgent() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    host.agentRunning("jagt", "ABC-1");
    when(host.input().pressTaskWindow("jagt", "ABC-1", WindowInput.Key.ESCAPE)).thenReturn(true);

    assertThat(typing.press("ABC-1", WindowInput.Key.ESCAPE)).isEqualTo("Pressed ESCAPE.");
  }

  @Test
  void refusesKeyWhereNoAgentRuns() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(host.screen().taskWindowState("jagt", "ABC-1"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));
    when(host.runtime().displayName()).thenReturn("Claude");

    assertThatThrownBy(() -> typing.press("ABC-1", WindowInput.Key.TAB))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("No Claude session is running");
    verify(host.input(), never()).pressTaskWindow(anyString(), anyString(), any());
  }

  @ParameterizedTest
  @CsvSource({"true,true", "false,false"})
  void countsTheInterruptOnlyWhereTheKeyLandsOnWorkingTurn(boolean landed, boolean counted) {
    state.putTask("ABC-1", inProgress);
    host.agentRunning("jagt", "ABC-1");
    when(host.screen().screenOf("jagt", "ABC-1"))
        .thenReturn(new Reading.Read<>("esc to interrupt"));
    when(host.roles().screen().working("esc to interrupt")).thenReturn(true);
    when(host.input().pressTaskWindow("jagt", "ABC-1", WindowInput.Key.ESCAPE)).thenReturn(landed);

    assertThat(typing.interrupt("ABC-1")).isEqualTo(counted);
  }

  @Test
  void interruptsNothingWhereTheSessionWaitsAtItsPrompt() {
    state.putTask("ABC-1", inProgress);
    host.agentRunning("jagt", "ABC-1");
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("❯ "));

    assertThat(typing.interrupt("ABC-1")).isFalse();
    verify(host.input(), never()).pressTaskWindow(anyString(), anyString(), any());
  }
}
