package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FreshStartsTest {

  @TempDir private Path root;

  private StateService state;
  private SessionRelay relay;
  private FreshStarts freshStarts;
  private final SessionHostModel host = SessionHostModel.claude();
  private final AtomicBoolean humanTyping = new AtomicBoolean(true);
  private final AtomicBoolean ownTurnOpen = new AtomicBoolean(false);
  private final AtomicBoolean windowUnreadable = new AtomicBoolean(false);
  private final AtomicReference<WindowScreen.WindowState> window =
      new AtomicReference<>(WindowScreen.WindowState.AGENT_RUNNING);

  @BeforeEach
  void readableConfigOverAnEmptyStateFile() throws Exception {
    state = stateService().withRoot(root).build();
    var wired = sessionWorld().withRoot(root).build(state, host);
    relay = wired.relay();
    freshStarts = wired.freshStarts();
    TaskState reviewPending =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build();
    state.putTask(
        "ABC-1", reviewPending.withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000))));
    when(host.screen().taskWindowState("jagt", "ABC-1"))
        .thenAnswer(_ -> {
          if (windowUnreadable.get()) {
            throw new WindowsUnreadable("tmux list-windows jagt failed (exit 1): server timed out");
          }
          return window.get();
        });
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(Optional.of("typed"));
    when(host.roles().screen().holdsDraft("typed")).thenAnswer(_ -> humanTyping.get());
    when(host.roles().transcript().humanExchangeOpen(root, Set.of(AgentWindows.NUDGE)))
        .thenAnswer(_ -> ownTurnOpen.get());
    when(host.roles().transcript().pastCacheLifetime(5_000L, Duration.ofHours(1))).thenReturn(true);
  }

  @Test
  void freshStartTellsTheCallerItWaitsWhereTheHumanHasUnsentInput() {
    String answer = relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    assertThat(answer)
        .contains("the human is in the agent's window")
        .contains("starts when that ends");
  }

  @Test
  void freshStartOpensNothingWhileTheHumanKeepsTyping() {
    relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");

    verify(host.tasks(), never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
  }

  @Test
  void freshStartOpensOnceTheHumanHasBeenGoneOnTwoConsecutiveReads() {
    relay.relayFresh("ABC-1", "Review round for http://mr/1.");
    humanTyping.set(false);

    freshStarts.startWaitingWhenFree("ABC-1");
    verify(host.tasks(), never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
    freshStarts.startWaitingWhenFree("ABC-1");

    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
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

    verify(host.tasks(), never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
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

    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
  }

  @Test
  void freshStartOpensOnceTheHumansWindowIsGone() {
    relay.relayFresh("ABC-1", "Review round for http://mr/1.");
    window.set(WindowScreen.WindowState.MISSING);

    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");

    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
  }

  @Test
  void freshStartWaitsWhileTheHumansOwnTurnIsOpenAndOpensOnceItEnds() {
    humanTyping.set(false);
    ownTurnOpen.set(true);

    relay.relayFresh("ABC-1", "Review round for http://mr/1.");
    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");
    verify(host.tasks(), never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
    ownTurnOpen.set(false);
    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");

    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
  }

  @Test
  @Tag("scenario:server-environment/a-start-waits-for-memory")
  void startsTheSessionTheMemoryWaitHeldBackBeforeTheServerRestarted() {
    humanTyping.set(false);
    state.reduce(
        "ABC-1",
        (reducer, task) ->
            reducer.books().marked(task, Turn.START_WAITS, "waits for memory: 2048 MB"));

    freshStarts.startWaitingWhenFree("ABC-1");

    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
    assertThat(state.task("ABC-1").orElseThrow().work().turnOrNone().mark(Turn.START_WAITS))
        .isNull();
  }

  @Test
  @Tag("scenario:server-environment/a-start-waits-for-memory")
  void startsNothingForTheTaskWhereNoMemoryWaitIsStored() {
    humanTyping.set(false);

    freshStarts.startWaitingWhenFree("ABC-1");

    verify(host.tasks(), never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
  }

  @Test
  void freshStartDoesNotWaitOnTurnJagtOpened() {
    humanTyping.set(false);

    relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
  }

  @Test
  void freshStartKeepsWaitingThroughReadThatFailsAndOpensOnceTheHumanIsGone() {
    relay.relayFresh("ABC-1", "Review round for http://mr/1.");
    windowUnreadable.set(true);
    humanTyping.set(false);
    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");
    verify(host.tasks(), never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
    windowUnreadable.set(false);

    freshStarts.startWaitingWhenFree("ABC-1");
    freshStarts.startWaitingWhenFree("ABC-1");

    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
  }
}
