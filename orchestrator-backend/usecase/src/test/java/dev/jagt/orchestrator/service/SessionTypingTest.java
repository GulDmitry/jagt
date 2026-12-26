package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("> "));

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
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("dialog"));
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
      when(host.roles().transcript().lastContextTokens(root))
          .thenReturn(new Reading.Read<>(200_000L));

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
}
