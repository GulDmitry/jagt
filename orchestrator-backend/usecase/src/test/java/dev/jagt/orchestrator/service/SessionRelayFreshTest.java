package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.usage.ModelTier;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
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
  private final SessionHostModel host = SessionHostModel.claude();

  @BeforeEach
  void wiresTheFreshStartsOverAnEmptyState() throws Exception {
    reviewPending = TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build();
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
    state = stateService().withRoot(root).build();
    relay = sessionWorld().withRoot(root).build(state, host).relay();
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
    when(host.roles().transcript().sessionLogOf(root))
        .thenReturn(Optional.of(Path.of("/logs/old.jsonl")));
    when(host.roles().transcript().conversationTail(root, 16_000, Set.of(AgentWindows.NUDGE)))
        .thenReturn(Optional.of("human: it is the second route"));
    when(host.changes().history(any(TaskState.class), eq(40))).thenReturn("abc123 Add export");

    relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    assertThat(Files.readString(root.resolve("task_context.md")))
        .startsWith("Review round for http://mr/1.")
        .contains("## Carried from the previous session", "human: it is the second route");
  }

  @Test
  void freshStartAnnouncesItsWaitOncePerTask() {
    state.putTask(
        "ABC-1", reviewPending.withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000))));
    when(host.roles().transcript().pastCacheLifetime(5_000L, Duration.ofHours(1))).thenReturn(true);
    host.agentRunning("jagt", "ABC-1");
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(Optional.of("typed"));
    when(host.roles().screen().holdsDraft("typed")).thenReturn(true);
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
  void restartsStoppedSessionOnTheNextRungWithTheSameTaskNotes() throws Exception {
    Files.writeString(root.resolve("task_notes.md"), "- tried the cache\n");
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .build()
            .withWork(
                w -> w.withTier(new ModelTier(List.of("sonnet at medium", "sonnet at high"), 1))));
    when(host.runtime().tiers())
        .thenReturn(
            List.of(new Rung("claude", "sonnet", "medium"), new Rung("claude", "sonnet", "high")));

    String said = relay.restartOnTier("ABC-1");

    assertThat(said).isEqualTo("session of ABC-1 started again on sonnet at high");
    verify(host.tasks())
        .openTaskWindow(
            "jagt",
            "jagt",
            "ABC-1",
            null,
            root,
            LaunchMode.WORK,
            new Rung("claude", "sonnet", "high"));
    assertThat(Files.readString(root.resolve("task_notes.md"))).isEqualTo("- tried the cache\n");
    assertThat(Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().tier()).current())
        .isEqualTo("sonnet at high");
  }

  @Test
  void restartsStoppedSessionInTheCliTheNextRungNamesFromTheSameTaskNotes() throws Exception {
    Files.writeString(root.resolve("task_notes.md"), "- tried the cache\n");
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withTier(new ModelTier(List.of("sonnet at medium", "codex gpt"), 1))));
    when(host.runtime().tiers())
        .thenReturn(List.of(new Rung("claude", "sonnet", "medium"), new Rung("codex", "gpt", "")));

    String said = relay.restartOnTier("ABC-1");

    assertThat(said).isEqualTo("session of ABC-1 started again on codex gpt");
    verify(host.tasks())
        .openTaskWindow(
            "jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, new Rung("codex", "gpt", ""));
    assertThat(Files.readString(root.resolve("task_notes.md"))).isEqualTo("- tried the cache\n");
    assertThat(state.task("ABC-1").orElseThrow().work().session().cli()).isEqualTo("codex");
  }

  @Test
  void refusesToRestartOnTierForSessionWithNoLadder() {
    state.putTask("ABC-1", inProgress);

    assertThatThrownBy(() -> relay.restartOnTier("ABC-1")).isInstanceOf(Refusal.class);
  }
}
