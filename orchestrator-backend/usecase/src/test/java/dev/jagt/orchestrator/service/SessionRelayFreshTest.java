package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.flow.view.Refusal;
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
import dev.jagt.orchestrator.task.usage.ModelTier;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionRelayFreshTest {

  @TempDir private Path root;

  private StateService state;
  private SessionRelay relay;
  private TaskState reviewPending;
  private TaskState inProgress;
  private final AgentRuntime agentRuntime = mock(AgentRuntime.class);
  private final AgentRoles roles = mock(AgentRoles.class, RETURNS_DEEP_STUBS);
  private final WorktreeDiffs changes = mock(WorktreeDiffs.class);
  private final TaskWindows taskWindows = mock(TaskWindows.class);
  private final WindowScreen windowScreen = mock(WindowScreen.class);

  @BeforeEach
  void wiresTheFreshStartsOverAnEmptyState() throws Exception {
    when(taskWindows.sessionName(null)).thenReturn("jagt");
    when(agentRuntime.models()).thenReturn(List.of("opus", "sonnet"));
    reviewPending = TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build();
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
    state = stateService().withRoot(root).build();
    relay =
        sessionWorld()
            .withRoot(root)
            .build(
                state,
                taskWindows,
                windowScreen,
                mock(WindowInput.class),
                agentRuntime,
                roles,
                changes)
            .relay();
  }

  @Test
  void tellsTheCallerFreshSessionWasStartedForRelayedRound() {
    state.putTask("ABC-1", reviewPending);

    String answer = relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    assertThat(answer).contains("a fresh session was started");
  }

  @Test
  void tellsTheCallerFreshSessionWasStartedForRoundRelayedBelowPendingInstruction() {
    state.putTask("ABC-1", reviewPending);

    String answer = relay.relayUnderFresh("ABC-1", "Review round for http://mr/1.");

    assertThat(answer).contains("a fresh session was started");
  }

  @Test
  void logsThatFreshSessionWasStartedBecauseTheRoundWasAlreadyHandedBack() {
    state.putTask("ABC-1", reviewPending);
    try (FakeLogCapture log = new FakeLogCapture(FreshStarts.class)) {

      relay.relayFresh("ABC-1", "Review round for http://mr/1.");

      assertThat(log.events())
          .filteredOn(event -> "agent session started fresh".equals(event.getMessage()))
          .flatExtracting(ILoggingEvent::getKeyValuePairs)
          .extracting(pair -> pair.key + "=" + pair.value)
          .contains("cause=the round was already handed back");
    }
  }

  @Test
  void freshStartForRoundCarriesTheOldConversation() throws Exception {
    state.putTask("ABC-1", reviewPending);
    when(roles.transcript().sessionLogOf(root)).thenReturn(Optional.of(Path.of("/logs/old.jsonl")));
    when(roles.transcript().conversationTail(root, 16_000, Set.of(AgentWindows.NUDGE)))
        .thenReturn(Optional.of("human: it is the second route"));
    when(changes.history(any(TaskState.class), eq(40))).thenReturn("abc123 Add export");

    relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    assertThat(Files.readString(root.resolve("task_context.md")))
        .startsWith("Review round for http://mr/1.")
        .contains("## Carried from the previous session", "human: it is the second route");
  }

  @Test
  void freshStartAnnouncesItsWaitOncePerTask() {
    state.putTask("ABC-1", reviewPending);
    when(windowScreen.taskWindowState("jagt", "ABC-1"))
        .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
    when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(Optional.of("typed"));
    when(roles.screen().holdsDraft("typed")).thenReturn(true);
    try (FakeLogCapture log = new FakeLogCapture(FreshStarts.class)) {

      relay.relayFresh("ABC-1", "Review round for http://mr/1.");
      int afterFirst =
          (int)
              log.events().stream()
                  .filter(event -> "fresh start waits".equals(event.getMessage()))
                  .count();
      relay.relayFresh("ABC-1", "Review round for http://mr/2.");

      assertThat(afterFirst).isEqualTo(1);
      assertThat(log.events())
          .filteredOn(event -> "fresh start waits".equals(event.getMessage()))
          .hasSize(1);
    }
  }

  @Test
  void restartsStoppedSessionOnTheTierTheTaskWasRaisedTo() throws Exception {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 1))));
    when(agentRuntime.models()).thenReturn(List.of("opus", "sonnet"));
    when(agentRuntime.tiers()).thenReturn(List.of("sonnet", "opus"));

    String said = relay.restartOnTier("ABC-1");

    assertThat(said).isEqualTo("session of ABC-1 started again on opus");
    verify(taskWindows)
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "opus");
    assertThat(Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().tier()).current())
        .isEqualTo("opus");
  }

  @Test
  void refusesToRestartOnTierForSessionWithNoLadder() {
    state.putTask("ABC-1", inProgress);

    assertThatThrownBy(() -> relay.restartOnTier("ABC-1")).isInstanceOf(Refusal.class);
  }
}
