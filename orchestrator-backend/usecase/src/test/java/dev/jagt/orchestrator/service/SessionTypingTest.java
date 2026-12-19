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
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SessionTypingTest {

  @TempDir private Path root;

  private StateService state;
  private SessionTyping typing;
  private TaskState inProgress;
  private TaskState idleInProgress;
  private final SessionHostModel host = SessionHostModel.claude();

  @BeforeEach
  void wiresTypingOverAnEmptyState() throws Exception {
    state = stateService().withRoot(root).build();
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
    idleInProgress =
        inProgress.withWork(w ->
            w.withSession(
                Session.defaults()
                    .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 5_000, null))));
    var wired = sessionWorld().withRoot(root).build(state, host);
    typing = wired.typing();
  }

  @Nested
  class WhenLineIsSaid {

    @Test
    void writesLineForFreshSessionInsteadOfTypingItIntoOneIdlePastItsCacheLifetime()
        throws Exception {
      state.putTask("ABC-1", idleInProgress);
      when(host.roles().transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
          .thenReturn(true);

      String answer = typing.say("ABC-1", "jagt was restarted.");

      assertThat(answer).contains("a fresh session was started");
      assertThat(Files.readString(root.resolve("task_context.md"))).contains("jagt was restarted.");
      verify(host.tasks())
          .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
      verify(host.input(), never()).nudgeTaskWindow(anyString(), anyString(), anyString());
    }

    @Test
    void typesHumansLineIntoTheRunningSessionWithoutTouchingTheRoundBriefOnDisk() throws Exception {
      Path worktree = Files.createDirectories(root.resolve("ABC-1-demo"));
      Files.writeString(worktree.resolve("task_context.md"), "Review round for http://mr/1.");
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.REVIEW_PENDING).build());
      host.agentRunning("jagt", "ABC-1");
      when(host.input().nudgeTaskWindow("jagt", "ABC-1", "no, answer 2 differently"))
          .thenReturn(true);

      typing.say("ABC-1", "no, answer 2 differently");

      assertThat(Files.readString(worktree.resolve("task_context.md")))
          .isEqualTo("Review round for http://mr/1.");
    }

    @Test
    void refusesLineForTaskWhoseAgentSessionIsGoneRatherThanRespawningOverIt() {
      state.putTask(
          "ABC-1", TaskStateBuilder.of("demo", root.toString(), TaskStatus.REVIEW_PENDING).build());
      when(host.screen().taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.DEAD_SHELL);
      when(host.runtime().displayName()).thenReturn("Claude");

      assertThatThrownBy(() -> typing.say("ABC-1", "no, answer 2 differently"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("No Claude session is running for ABC-1");
    }

    @Test
    void confirmsLineWasSaidToTheRunningAgent() {
      state.putTask(
          "ABC-1", TaskStateBuilder.of("demo", root.toString(), TaskStatus.REVIEW_PENDING).build());
      host.agentRunning("jagt", "ABC-1");
      when(host.input().nudgeTaskWindow("jagt", "ABC-1", "answer 2 differently")).thenReturn(true);

      assertThat(typing.say("ABC-1", "answer 2 differently")).isEqualTo("Said to the agent.");
    }

    @Test
    void typesLineIntoTheRunningSessionAndSaysSo() {
      state.putTask("ABC-1", inProgress);
      host.agentRunning("jagt", "ABC-1");
      when(host.input().nudgeTaskWindow("jagt", "ABC-1", "use the cache")).thenReturn(true);
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(Optional.of("> "));

      String answer = typing.say("ABC-1", "use the cache");

      assertThat(answer).isEqualTo("Said to the agent.");
      verify(host.input()).nudgeTaskWindow("jagt", "ABC-1", "use the cache");
    }

    @Test
    void typesLineIntoColdSessionSittingAtAnOpenDialogInsteadOfStartingFreshOne() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
              .build()
              .withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000))));
      host.agentRunning("jagt", "ABC-1");
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(Optional.of("dialog"));
      when(host.roles().screen().unansweredPrompt("dialog"))
          .thenReturn(Optional.of("waiting on a permission dialog"));
      when(host.roles().transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
          .thenReturn(true);
      when(host.input().nudgeTaskWindow("jagt", "ABC-1", "1")).thenReturn(true);

      String answer = typing.say("ABC-1", "1");

      assertThat(answer).isEqualTo("Said to the agent.");
      verify(host.tasks(), never())
          .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
    }

    @Test
    void relaysLineToFreshSessionWhereTheLastCallPassedTheContextLimit() {
      state.putTask("ABC-1", inProgress);
      host.agentRunning("jagt", "ABC-1");
      when(host.roles().transcript().lastContextTokens(root)).thenReturn(OptionalLong.of(200_000));

      typing.say("ABC-1", "use the cache");

      assertThat(root.resolve("task_context.md")).content().startsWith("use the cache");
      verify(host.input(), never()).nudgeTaskWindow(anyString(), anyString(), anyString());
    }

    @Test
    void refusesLineWhereNoSessionIsRunningForTheTask() {
      state.putTask("ABC-1", inProgress);
      when(host.screen().taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.MISSING);

      assertThatThrownBy(() -> typing.say("ABC-1", "use the cache"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("restart the agent");
      verify(host.input(), never()).nudgeTaskWindow(anyString(), anyString(), anyString());
    }

    @Test
    void refusesLineWhenJagtWasStoppedBeforeItWasSeenToLeaveTheInputAndKeepsTheStop() {
      state.putTask("ABC-1", inProgress);
      host.agentRunning("jagt", "ABC-1");
      when(host.input().nudgeTaskWindow("jagt", "ABC-1", "use the cache"))
          .thenAnswer(_ -> {
            Thread.currentThread().interrupt();
            return true;
          });

      Throwable refused =
          org.assertj.core.api.Assertions.catchThrowable(
              () -> typing.say("ABC-1", "use the cache"));
      boolean stopKept = Thread.interrupted();

      assertThat(refused)
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("jagt stopped before the line was seen to leave the input");
      assertThat(stopKept).isTrue();
    }
  }

  @Nested
  class WhenLineIsRunOrKeyPressed {

    @Test
    void typesLineBehindTheShellEscapeIntoTheRunningSession() {
      state.putTask("ABC-1", inProgress);
      host.agentRunning("jagt", "ABC-1");
      when(host.roles().launch().shellEscape()).thenReturn(Optional.of("!"));
      when(host.input().nudgeTaskWindow("jagt", "ABC-1", "!ls -la")).thenReturn(true);
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(Optional.of("> "));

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
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(Optional.of("> "));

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
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(Optional.of("> "));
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
          .thenReturn(WindowScreen.WindowState.DEAD_SHELL);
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
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(Optional.of("esc to interrupt"));
      when(host.roles().screen().working("esc to interrupt")).thenReturn(true);
      when(host.input().pressTaskWindow("jagt", "ABC-1", WindowInput.Key.ESCAPE))
          .thenReturn(landed);

      assertThat(typing.interrupt("ABC-1")).isEqualTo(counted);
    }

    @Test
    void interruptsNothingWhereTheSessionWaitsAtItsPrompt() {
      state.putTask("ABC-1", inProgress);
      host.agentRunning("jagt", "ABC-1");
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(Optional.of("❯ "));

      assertThat(typing.interrupt("ABC-1")).isFalse();
      verify(host.input(), never()).pressTaskWindow(anyString(), anyString(), any());
    }
  }

  @Nested
  class WhenTheLineLeftTheInputButNeverSent {

    @BeforeEach
    void theLineSitsInTheAgentsInput() {
      state.putTask(
          "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
      host.agentRunning("jagt", "ABC-1");
      when(host.input().nudgeTaskWindow("jagt", "ABC-1", "use the cache")).thenReturn(true);
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(Optional.of("> use the cache"));
      when(host.roles().screen().draft("> use the cache")).thenReturn(Optional.of("use the cache"));
    }

    @Test
    void refusesLineTheWindowTookButClosedBeforeItLeftTheInput() {
      when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(false);

      assertThatThrownBy(() -> typing.say("ABC-1", "use the cache"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("its window closed before the line left its input");
    }

    @Test
    void refusesLineThatStaysUnsentAfterEnterWasPressedFourTimes() {
      when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      assertThatThrownBy(() -> typing.say("ABC-1", "use the cache"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining(
              "still sat unsent in the agent's input after Enter was pressed 4 times");
      verify(host.input(), org.mockito.Mockito.times(3)).submitTaskWindow("jagt", "ABC-1");
    }
  }
}
