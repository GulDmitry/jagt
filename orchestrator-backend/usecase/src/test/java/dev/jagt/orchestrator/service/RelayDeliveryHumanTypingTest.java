package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RelayDeliveryHumanTypingTest {

  @TempDir private Path root;

  private StateService state;
  private SessionRelay relay;
  private TaskState inProgress;
  private final SessionHostModel host = SessionHostModel.claude();

  @BeforeEach
  void wiresDeliveryOverAnEmptyState() throws Exception {
    state = stateService().withRoot(root).build();
    relay = sessionWorld().withRoot(root).build(state, host).relay();
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
  }

  @Test
  void typesNoNudgeIntoDraftTheHumanIsComposing() {
    state.putTask("ABC-1", inProgress);
    host.agentRunning("jagt", "ABC-1");
    when(host.screen().screenOf("jagt", "ABC-1"))
        .thenReturn(new Reading.Read<>("> where is the merge re"));
    when(host.roles().screen().holdsDraft("> where is the merge re")).thenReturn(true);

    String answer = relay.writeTaskContext("ABC-1", "new instructions");

    assertThat(answer).contains("the human is typing in the agent's window");
    verify(host.input(), after(1500).never())
        .nudgeTaskWindow(anyString(), anyString(), anyString());
  }

  @Test
  void sendsItsOwnUnsentNudgeInsteadOfWaitingForIt() {
    state.putTask("ABC-1", inProgress);
    host.agentRunning("jagt", "ABC-1");
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("> nudge"));
    when(host.roles().screen().holdsDraft("> nudge")).thenReturn(true);
    when(host.roles().screen().draft("> nudge")).thenReturn(Optional.of(AgentWindows.NUDGE));
    when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

    String answer = relay.writeTaskContext("ABC-1", "new instructions");

    assertThat(answer).doesNotContain("the human is typing");
    verify(host.input()).submitTaskWindow("jagt", "ABC-1");
  }

  @Test
  void nudgesOnceTheHumanHasSentTheirDraft() {
    state.putTask("ABC-1", inProgress);
    host.agentRunning("jagt", "ABC-1");
    when(host.screen().screenOf("jagt", "ABC-1"))
        .thenReturn(new Reading.Read<>("> where is the merge re"))
        .thenReturn(new Reading.Read<>("> "));
    when(host.roles().screen().holdsDraft("> where is the merge re")).thenReturn(true);

    relay.writeTaskContext("ABC-1", "new instructions");

    verify(host.input(), timeout(5000)).nudgeTaskWindow("jagt", "ABC-1", AgentWindows.NUDGE);
  }

  @Test
  void nudgesAtOnceWhereTheScreenCannotBeReadSinceNoDraftIsKnown() {
    state.putTask("ABC-1", inProgress);
    host.agentRunning("jagt", "ABC-1");
    when(host.screen().screenOf("jagt", "ABC-1"))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));
    when(host.input().nudgeTaskWindow("jagt", "ABC-1", AgentWindows.NUDGE)).thenReturn(true);

    String answer = relay.writeTaskContext("ABC-1", "new instructions");

    assertThat(answer).contains("the agent was nudged");
  }

  @Test
  void nudgesNothingOnceTheWindowIsGoneWhileTheHumanWasTyping() {
    state.putTask("ABC-1", inProgress);
    when(host.screen().taskWindowState("jagt", "ABC-1"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING))
        .thenReturn(new Reading.Gone<>());
    when(host.roles().screen().holdsDraft("> where is the merge re")).thenReturn(true);
    when(host.screen().screenOf("jagt", "ABC-1"))
        .thenReturn(new Reading.Read<>("> where is the merge re"))
        .thenReturn(new Reading.Read<>("> "));

    relay.writeTaskContext("ABC-1", "new instructions");

    verify(host.input(), after(2500).never())
        .nudgeTaskWindow(anyString(), anyString(), anyString());
  }

  @Test
  void pressesEnterAgainOnTheNudgeTypedOnceTheHumanSentTheirDraftAndItStayedUnsent() {
    state.putTask("ABC-1", inProgress);
    String draft = "> where is the merge re";
    String left = "❯ " + AgentWindows.NUDGE;
    host.agentRunning("jagt", "ABC-1");
    when(host.screen().screenOf("jagt", "ABC-1"))
        .thenReturn(new Reading.Read<>(draft))
        .thenReturn(new Reading.Read<>("> "))
        .thenReturn(new Reading.Read<>(left))
        .thenReturn(new Reading.Read<>("> "));
    when(host.roles().screen().holdsDraft(draft)).thenReturn(true);
    when(host.roles().screen().draft(left)).thenReturn(Optional.of(AgentWindows.NUDGE));
    when(host.input().nudgeTaskWindow("jagt", "ABC-1", AgentWindows.NUDGE)).thenReturn(true);
    when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

    relay.writeTaskContext("ABC-1", "new instructions");

    verify(host.input(), timeout(5000)).submitTaskWindow("jagt", "ABC-1");
  }
}
