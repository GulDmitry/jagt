package dev.jagt.orchestrator.service.relay;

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
import dev.jagt.orchestrator.service.AgentWindows;
import dev.jagt.orchestrator.service.FreshReason;
import dev.jagt.orchestrator.service.SessionHostModel;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionRelayColdPromptTest {

  @TempDir private Path root;

  private StateService state;
  private SessionRelay relay;
  private TaskState reviewPending;
  private TaskState inProgress;
  private final SessionHostModel host = SessionHostModel.claude();

  @BeforeEach
  void wiresTheRelayOverAnEmptyState() throws Exception {
    state = stateService().withRoot(root).build();
    relay = sessionWorld().withRoot(root).build(state, host).relay();
    reviewPending = TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build();
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
  }

  @Test
  void startsFreshSessionForColdPromptWhateverTheConversationsCacheSays() {
    state.putTask("ABC-1", inProgress);

    relay.relayUnderCold("ABC-1", "and handle empty files", FreshReason.COLD_PROMPT);

    assertThat(root.resolve("task_context.md"))
        .content()
        .startsWith("and handle empty files\n\n## Carried from the previous session");
    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
  }

  @Test
  void startsFreshSessionForPromptToSessionPastItsContextLimit() {
    state.putTask("ABC-1", inProgress);

    boolean started =
        relay.relayUnderCold("ABC-1", "and handle empty files", FreshReason.CONTEXT_LIMIT);

    assertThat(started).isTrue();
    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
  }

  @Test
  void startsNoSecondFreshSessionRightAfterOneStartedForTheContextLimit() {
    state.putTask("ABC-1", inProgress);
    relay.relayUnderCold("ABC-1", "and handle empty files", FreshReason.CONTEXT_LIMIT);

    boolean started = relay.relayUnderCold("ABC-1", "and again", FreshReason.CONTEXT_LIMIT);

    assertThat(started).isFalse();
  }

  @Test
  void startsTheSessionRecordOverWhenFreshSessionIsStarted() {
    state.putTask(
        "ABC-1",
        reviewPending.withWork(w ->
            w.withSession(
                Session.defaults()
                    .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 5_000, null))
                    .withMovedAt(5_000))));

    relay.relayUnderCold("ABC-1", "and handle empty files", FreshReason.COLD_PROMPT);

    assertThat(state.task("ABC-1").orElseThrow().work().session())
        .isEqualTo(Session.startedOver(Session.defaults()));
  }

  @Test
  void coldPromptTheHumanTypedStartsFreshSessionAtOnceWhileTheirOwnTurnIsOpen() {
    state.putTask(
        "ABC-1", reviewPending.withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000))));
    host.agentRunning("jagt", "ABC-1");
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("typed"));
    when(host.roles().screen().holdsDraft("typed")).thenReturn(true);
    when(host.roles().transcript().humanExchangeOpen(root, Set.of(AgentWindows.NUDGE)))
        .thenReturn(new Reading.Read<>(true));

    boolean started =
        relay.relayUnderCold("ABC-1", "and handle empty files", FreshReason.COLD_PROMPT);

    assertThat(started).isTrue();
    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
  }

  @Test
  void coldPromptStartsNothingWhereTheAgentsQuestionIsUnanswered() {
    state.putTask(
        "ABC-1",
        reviewPending.withWork(work -> work.withSession(Session.defaults().withMovedAt(5_000))));
    host.agentRunning("jagt", "ABC-1");
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("typed"));
    when(host.roles().screen().unansweredPrompt("typed")).thenReturn(Optional.of("Proceed?"));

    boolean started =
        relay.relayUnderCold("ABC-1", "and handle empty files", FreshReason.COLD_PROMPT);

    assertThat(started).isFalse();
    verify(host.tasks(), never())
        .openTaskWindow(anyString(), anyString(), anyString(), any(), any(), any(), any());
  }
}
