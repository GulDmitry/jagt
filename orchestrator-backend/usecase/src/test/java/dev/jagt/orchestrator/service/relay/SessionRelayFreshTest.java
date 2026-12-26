package dev.jagt.orchestrator.service.relay;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.service.AgentWindows;
import dev.jagt.orchestrator.service.FreshStarts;
import dev.jagt.orchestrator.service.SessionHostModel;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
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
  private final SessionHostModel host = SessionHostModel.claude();

  @BeforeEach
  void wiresTheFreshStartsOverAnEmptyState() throws Exception {
    reviewPending = TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build();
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
        .thenReturn(new Reading.Read<>(Path.of("/logs/old.jsonl")));
    when(host.roles().transcript().conversationTail(root, 16_000, Set.of(AgentWindows.NUDGE)))
        .thenReturn(new Reading.Read<>("human: it is the second route"));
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
}
