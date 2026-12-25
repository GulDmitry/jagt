package dev.jagt.orchestrator.surface.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentWords;
import dev.jagt.orchestrator.service.FreshReason;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

class PromptGateTest {

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final AgentWords words = mock(AgentWords.class);
  private final SessionActivity activity = mock(SessionActivity.class);
  private final PromptGate gate = new PromptGate(sessions, words, activity);
  private final TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();

  @Test
  void blocksColdPromptOnlyAfterItWasRelayedToFreshSession() {
    when(activity.freshReason(task, Optional.empty()))
        .thenReturn(Optional.of(FreshReason.COLD_PROMPT));
    when(activity.handOverClause(FreshReason.COLD_PROMPT)).thenReturn("it idled");
    when(words.blockedPrompt(anyString())).thenReturn("{\"decision\": \"block\"}");
    when(sessions.relayUnderCold("ABC-1", "now handle empty files", FreshReason.COLD_PROMPT))
        .thenReturn(true);

    String answered = gate.answer("ABC-1", task, "now handle empty files", Optional.empty());

    assertThat(answered).isEqualTo("{\"decision\": \"block\"}");
    InOrder order = inOrder(sessions, words);
    order
        .verify(sessions)
        .relayUnderCold("ABC-1", "now handle empty files", FreshReason.COLD_PROMPT);
    order.verify(words).blockedPrompt(anyString());
  }

  @Test
  void handOverLineNamesTheContextThresholdWherePromptPassedTheContextLimit() {
    when(activity.freshReason(task, Optional.empty()))
        .thenReturn(Optional.of(FreshReason.CONTEXT_LIMIT));
    when(activity.handOverClause(FreshReason.CONTEXT_LIMIT))
        .thenReturn("this one's last call held over 150000 tokens of context");
    when(sessions.relayUnderCold("ABC-1", "go on", FreshReason.CONTEXT_LIMIT)).thenReturn(true);
    ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);

    gate.answer("ABC-1", task, "go on", Optional.empty());

    verify(words).blockedPrompt(reason.capture());
    assertThat(reason.getValue())
        .contains("fresh session", "working on it now", "over 150000 tokens of context")
        .doesNotContainIgnoringCase("blocked")
        .doesNotContainIgnoringCase("refused")
        .doesNotContainIgnoringCase("failed");
  }

  @Test
  void letsPromptThroughWhenNoFreshSessionStarted() {
    when(activity.freshReason(task, Optional.empty()))
        .thenReturn(Optional.of(FreshReason.COLD_PROMPT));
    when(sessions.relayUnderCold("ABC-1", "go on", FreshReason.COLD_PROMPT)).thenReturn(false);

    String answered = gate.answer("ABC-1", task, "go on", Optional.empty());

    assertThat(answered).isEmpty();
    verify(words, never()).blockedPrompt(anyString());
  }

  @Test
  void letsPromptThroughWhenItCouldNotBeRelayed() {
    when(activity.freshReason(task, Optional.empty()))
        .thenReturn(Optional.of(FreshReason.COLD_PROMPT));
    doThrow(new IllegalStateException("tmux down"))
        .when(sessions)
        .relayUnderCold("ABC-1", "go on", FreshReason.COLD_PROMPT);

    String answered = gate.answer("ABC-1", task, "go on", Optional.empty());

    assertThat(answered).isEmpty();
    verify(words, never()).blockedPrompt(anyString());
  }

  @Test
  void letsPromptThroughWhenNoTaskOwnsTheWorktree() {
    String answered = gate.answer("ABC-1", null, "go on", Optional.empty());

    assertThat(answered).isEmpty();
    verify(sessions, never()).relayUnderCold(anyString(), anyString(), any());
  }

  @Test
  void letsPromptThroughWhereNoThresholdWasPassed() {
    when(activity.freshReason(task, Optional.empty())).thenReturn(Optional.empty());

    String answered = gate.answer("ABC-1", task, "go on", Optional.empty());

    assertThat(answered).isEmpty();
    verify(sessions, never()).relayUnderCold(anyString(), anyString(), any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"/compact", "/clear", "look at [Image #1] please"})
  void letsSlashCommandOrPastedImageThroughEvenInStaleSession(String typed) {
    when(activity.freshReason(task, Optional.empty()))
        .thenReturn(Optional.of(FreshReason.COLD_PROMPT));

    String answered = gate.answer("ABC-1", task, typed, Optional.empty());

    assertThat(answered).isEmpty();
    verify(sessions, never()).relayUnderCold(anyString(), anyString(), any());
  }
}
