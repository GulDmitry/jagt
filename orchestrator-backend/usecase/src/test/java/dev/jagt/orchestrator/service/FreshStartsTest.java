package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.ArgumentMatchers.any;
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
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FreshStartsTest {

  @TempDir private Path root;

  private SessionRelay relay;
  private FreshStarts freshStarts;
  private final TaskWindows taskWindows = mock(TaskWindows.class);
  private final WindowScreen windowScreen = mock(WindowScreen.class);
  private final AgentRuntime agentRuntime = mock(AgentRuntime.class);
  private final AgentRoles roles = mock(AgentRoles.class, RETURNS_DEEP_STUBS);
  private final AtomicBoolean humanTyping = new AtomicBoolean(true);
  private final AtomicBoolean ownTurnOpen = new AtomicBoolean(false);
  private final AtomicBoolean windowUnreadable = new AtomicBoolean(false);
  private final AtomicReference<WindowScreen.WindowState> window =
      new AtomicReference<>(WindowScreen.WindowState.AGENT_RUNNING);

  @BeforeEach
  void readableConfigOverAnEmptyStateFile() throws Exception {
    StateService state = stateService().withRoot(root).build();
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
    relay = wired.relay();
    freshStarts = wired.freshStarts();
    when(taskWindows.sessionName(null)).thenReturn("jagt");
    when(agentRuntime.models()).thenReturn(List.of("opus", "sonnet"));
    when(agentRuntime.displayName()).thenReturn("Claude");
    TaskState reviewPending =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build();
    state.putTask(
        "ABC-1", reviewPending.withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000))));
    when(windowScreen.taskWindowState("jagt", "ABC-1"))
        .thenAnswer(_ -> {
          if (windowUnreadable.get()) {
            throw new WindowsUnreadable("tmux list-windows jagt failed (exit 1): server timed out");
          }
          return window.get();
        });
    when(windowScreen.screenOf("jagt", "ABC-1")).thenReturn(Optional.of("typed"));
    when(roles.screen().holdsDraft("typed")).thenAnswer(_ -> humanTyping.get());
    when(roles.transcript().humanExchangeOpen(root, Set.of(AgentWindows.NUDGE)))
        .thenAnswer(_ -> ownTurnOpen.get());
  }

  @Test
  void freshStartTellsTheCallerItWaitsWhereTheHumanHasUnsentInput() {
    String answer = relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    assertThat(answer).contains("starts when they are done");
  }

  @Test
  void freshStartOpensNothingWhileTheHumanKeepsTyping() {
    relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");

    verify(taskWindows, never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), anyString());
  }

  @Test
  void freshStartOpensOnceTheHumanHasBeenGoneOnTwoConsecutiveReads() {
    relay.relayFresh("ABC-1", "Review round for http://mr/1.");
    humanTyping.set(false);

    freshStarts.startWaitingWhenFree("ABC-1");
    verify(taskWindows, never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), anyString());
    freshStarts.startWaitingWhenFree("ABC-1");

    verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
  }

  @Test
  void freshStartWaitsAgainWhenTheHumanTypesAgainBetweenTheTwoReads() {
    relay.relayFresh("ABC-1", "Review round for http://mr/1.");
    humanTyping.set(false);
    freshStarts.startWaitingWhenFree("ABC-1");
    humanTyping.set(true);
    freshStarts.startWaitingWhenFree("ABC-1");
    humanTyping.set(false);

    freshStarts.startWaitingWhenFree("ABC-1");

    verify(taskWindows, never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), anyString());
  }

  @Test
  void freshStartOpensOnceTheHumanIsFinallyDoneAfterTypingAgain() {
    relay.relayFresh("ABC-1", "Review round for http://mr/1.");
    humanTyping.set(false);
    freshStarts.startWaitingWhenFree("ABC-1");
    humanTyping.set(true);
    freshStarts.startWaitingWhenFree("ABC-1");
    humanTyping.set(false);
    freshStarts.startWaitingWhenFree("ABC-1");

    freshStarts.startWaitingWhenFree("ABC-1");

    verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
  }

  @Test
  void freshStartOpensOnceTheHumansWindowIsGone() {
    relay.relayFresh("ABC-1", "Review round for http://mr/1.");
    window.set(WindowScreen.WindowState.MISSING);

    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");

    verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
  }

  @Test
  void freshStartWaitsWhileTheHumansOwnTurnIsOpenAndOpensOnceItEnds() {
    humanTyping.set(false);
    ownTurnOpen.set(true);

    relay.relayFresh("ABC-1", "Review round for http://mr/1.");
    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");
    verify(taskWindows, never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), anyString());
    ownTurnOpen.set(false);
    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");

    verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
  }

  @Test
  void freshStartDoesNotWaitOnTurnJagtOpened() {
    humanTyping.set(false);

    relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
  }

  @Test
  void freshStartKeepsWaitingThroughReadThatFailsAndOpensOnceTheHumanIsGone() {
    relay.relayFresh("ABC-1", "Review round for http://mr/1.");
    windowUnreadable.set(true);
    humanTyping.set(false);
    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");
    verify(taskWindows, never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), anyString());
    windowUnreadable.set(false);

    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");

    verify(taskWindows).openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, "");
  }
}
