package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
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
import dev.jagt.orchestrator.task.review.Untaken;
import dev.jagt.orchestrator.task.session.Session;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionRelayTest {

  @TempDir private Path root;

  private StateService state;
  private SessionRelay relay;
  private TaskState reviewPending;
  private TaskState inProgress;
  private final TaskWindows taskWindows = mock(TaskWindows.class);
  private final WindowScreen windowScreen = mock(WindowScreen.class);
  private final WindowInput windowInput = mock(WindowInput.class);
  private final WorktreeDiffs changes = mock(WorktreeDiffs.class);
  private final AgentRuntime agentRuntime = mock(AgentRuntime.class);
  private final AgentRoles roles = mock(AgentRoles.class, RETURNS_DEEP_STUBS);

  @BeforeEach
  void wiresTheRelayOverAnEmptyState() throws Exception {
    state = stateService().withRoot(root).build();
    var wired =
        sessionWorld()
            .withRoot(root)
            .build(state, taskWindows, windowScreen, windowInput, agentRuntime, roles, changes);
    relay = wired.relay();
    when(taskWindows.sessionName(null)).thenReturn("jagt");
    when(agentRuntime.models()).thenReturn(List.of("opus", "sonnet"));
    when(agentRuntime.displayName()).thenReturn("Claude");
    reviewPending = TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build();
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
  }

  @Nested
  class WhenInstructionsAreWritten {

    @Test
    void startsFreshSessionForNewInstructionsWhenTheConversationIdledPastItsCacheLifetime() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(w ->
                  w.withSession(
                      Session.defaults()
                          .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 5_000, null)))));
      when(roles.transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
          .thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "Review round for http://mr/1.");

      assertThat(answer)
          .isEqualTo(
              "Instructions written to task_context.md; a fresh session was started to read"
                  + " them with task_notes.md.");
      verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
      verify(windowInput, never()).nudgeTaskWindow(anyString(), anyString(), anyString());
    }

    @Test
    void startsFreshSessionForNewInstructionsWhenAnOpenTurnSignedNothingPastTheCacheLifetime() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
              .build()
              .withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000))));
      when(roles.transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
          .thenReturn(true);

      relay.writeTaskContext("ABC-1", "Review round for http://mr/1.");

      verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
      verify(windowInput, never()).nudgeTaskWindow(anyString(), anyString(), anyString());
    }

    @Test
    void startsFreshSessionWhenTheDraftItWaitedOnOutlastedTheCacheLifetime() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(w ->
                  w.withSession(
                      Session.defaults()
                          .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 5_000, null)))));
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowScreen.screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("> where is the merge re"))
          .thenReturn(Optional.of("> "));
      when(roles.screen().holdsDraft("> where is the merge re")).thenReturn(true);
      when(roles.transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
          .thenReturn(false, true);

      relay.writeTaskContext("ABC-1", "Review round for http://mr/1.");

      verify(taskWindows, timeout(5000))
          .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
      verify(windowInput, never()).nudgeTaskWindow(anyString(), anyString(), anyString());
    }

    @Test
    void startsFreshSessionForWorkOnHandedBackRoundThoughTheConversationIsStillCached() {
      state.putTask("ABC-1", reviewPending);
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);

      relay.relayFresh("ABC-1", "Review round for http://mr/1.");

      verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
      verify(windowInput, never()).nudgeTaskWindow(anyString(), anyString(), anyString());
    }

    @Test
    void replacesTheRelayForNewRoundOfWork() throws Exception {
      Path worktree = Files.createDirectories(root.resolve("ABC-1-demo"));
      Files.writeString(worktree.resolve("task_context.md"), "STALE: last round");
      state.putTask(
          "ABC-1", TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.CI_POLLING).build());

      relay.writeTaskContext("ABC-1", "NEW ROUND: fix the pipeline");

      assertThat(Files.readString(worktree.resolve("task_context.md")))
          .isEqualTo("NEW ROUND: fix the pipeline")
          .doesNotContain("STALE");
    }

    @Test
    void carriesAnUntakenReviewRoundBesideTheInstructionThatFollowsIt() throws Exception {
      Path worktree = Files.createDirectories(root.resolve("ABC-42-demo"));
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.CI_POLLING)
              .round(rb ->
                  rb.untaken(
                      new Untaken(
                          "a1b2c3d4e5f60718", List.of("105840"), "ROUND: answer note 105840")))
              .build());

      relay.writeTaskContext("ABC-42", "SHIP: commit and push");

      assertThat(Files.readString(worktree.resolve("task_context.md")))
          .contains("SHIP: commit and push", "ROUND: answer note 105840");
    }

    @Test
    void keepsPendingInstructionAboveWhatIsRelayedUnderIt() throws Exception {
      Path worktree = Files.createDirectories(root.resolve("ABC-42-demo"));
      Files.writeString(
          worktree.resolve("task_context.md"), "Resolve the conflict in /src/ABC-42-deploy.");
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.DEPLOY_CONFLICT).build());

      relay.relayUnder("ABC-42", "Keep both imports.");

      assertThat(Files.readString(worktree.resolve("task_context.md")))
          .contains("Resolve the conflict in /src/ABC-42-deploy.", "Keep both imports.");
    }

    @Test
    void replacesTheEarlierAdditionUnderPendingInstructionSoTheFileStaysBounded() throws Exception {
      Path worktree = Files.createDirectories(root.resolve("ABC-42-demo"));
      Files.writeString(
          worktree.resolve("task_context.md"), "Resolve the conflict in /src/ABC-42-deploy.");
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("demo", worktree.toString(), TaskStatus.DEPLOY_CONFLICT).build());
      relay.relayUnder("ABC-42", "Keep both imports.");

      relay.relayUnder("ABC-42", "Drop the old import.");

      assertThat(Files.readString(worktree.resolve("task_context.md")))
          .contains("Resolve the conflict in /src/ABC-42-deploy.", "Drop the old import.")
          .doesNotContain("Keep both imports.");
    }

    @Test
    void tellsTheCallerTheSessionWasReenteredWhenInstructionsAreRelayedUnderPendingOne() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", root.toString(), TaskStatus.DEPLOY_CONFLICT).build());

      String answer = relay.relayUnder("ABC-1", "Keep both imports.");

      assertThat(answer).contains("was down, so it was re-entered");
    }
  }

  @Nested
  class WhenTheHumansPromptFindsTheSessionCold {

    @Test
    void startsFreshSessionForColdPromptWhateverTheConversationsCacheSays() {
      state.putTask("ABC-1", inProgress);

      relay.relayUnderCold("ABC-1", "and handle empty files");

      assertThat(root.resolve("task_context.md"))
          .content()
          .startsWith("and handle empty files\n\n## Carried from the previous session");
      verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
    }

    @Test
    void startsTheSessionRecordOverWhenFreshSessionIsStarted() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(w ->
                  w.withSession(
                      Session.defaults()
                          .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 5_000, null))
                          .withMovedAt(5_000))));

      relay.relayUnderCold("ABC-1", "and handle empty files");

      assertThat(state.task("ABC-1").orElseThrow().work().session())
          .isEqualTo(Session.startedOver(Session.defaults()));
    }

    @Test
    void coldPromptTheHumanTypedStartsFreshSessionAtOnceWhileTheirOwnTurnIsOpen() {
      state.putTask(
          "ABC-1",
          reviewPending.withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000))));
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(Optional.of("typed"));
      when(roles.screen().holdsDraft("typed")).thenReturn(true);
      when(roles.transcript().humanExchangeOpen(root, Set.of(AgentWindows.NUDGE))).thenReturn(true);

      boolean started = relay.relayUnderCold("ABC-1", "and handle empty files");

      assertThat(started).isTrue();
      verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
    }

    @Test
    void coldPromptStartsNothingWhereTheAgentsQuestionIsUnanswered() {
      state.putTask(
          "ABC-1",
          reviewPending.withWork(work -> work.withSession(Session.defaults().withMovedAt(5_000))));
      when(windowScreen.taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(Optional.of("typed"));
      when(roles.screen().unansweredPrompt("typed")).thenReturn(Optional.of("Proceed?"));

      boolean started = relay.relayUnderCold("ABC-1", "and handle empty files");

      assertThat(started).isFalse();
      verify(taskWindows, never())
          .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), anyString());
    }
  }
}
