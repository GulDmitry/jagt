package dev.jagt.orchestrator.surface.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

class PromptGateTest {

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final AgentWords words = mock(AgentWords.class);
  private final AgentTranscript transcript = mock(AgentTranscript.class);
  private final ConfigService config = mock(ConfigService.class);
  private final TaskState idle =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
          .build()
          .withWork(w ->
              w.withSession(
                  Session.defaults()
                      .withMovedAt(1_000)
                      .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 5_000, null))));

  PromptGateTest() {
    when(config.load()).thenReturn(ConfigFile.defaults());
  }

  @Test
  void blocksColdPromptOnlyAfterItWasRelayedToFreshSession() {
    when(transcript.pastCacheLifetime(5_000L, Duration.ofHours(1))).thenReturn(true);
    when(words.blockedPrompt(anyString())).thenReturn("{\"decision\": \"block\"}");
    when(sessions.relayUnderCold("ABC-1", "now handle empty files")).thenReturn(true);

    String answered =
        new PromptGate(sessions, words, transcript, config)
            .answer("ABC-1", idle, "now handle empty files");

    assertThat(answered).isEqualTo("{\"decision\": \"block\"}");
    InOrder order = inOrder(sessions, words);
    order.verify(sessions).relayUnderCold("ABC-1", "now handle empty files");
    order.verify(words).blockedPrompt(anyString());
  }

  @Test
  void tellsTheHumanTheMessageMovedToOneFreshSessionWorkingOnIt() {
    when(transcript.pastCacheLifetime(5_000L, Duration.ofHours(1))).thenReturn(true);
    when(sessions.relayUnderCold("ABC-1", "go on")).thenReturn(true);
    ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);

    new PromptGate(sessions, words, transcript, config).answer("ABC-1", idle, "go on");

    verify(words).blockedPrompt(reason.capture());
    assertThat(reason.getValue())
        .contains("fresh session", "working on it now", "idle for over 1h")
        .doesNotContainIgnoringCase("blocked")
        .doesNotContainIgnoringCase("refused")
        .doesNotContainIgnoringCase("failed");
  }

  @Test
  void callsSessionColdFromTheStampTheRelayUses() {
    when(transcript.pastCacheLifetime(1_000L, Duration.ofHours(1))).thenReturn(true);

    String answered =
        new PromptGate(sessions, words, transcript, config).answer("ABC-1", idle, "go on");

    assertThat(answered).isEmpty();
    verify(sessions, never()).relayUnderCold(anyString(), anyString());
  }

  @Test
  void relaysPromptToFreshSessionWhenAnOpenTurnSignedNothingPastTheCacheLifetime() {
    TaskState working = idle.withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000)));
    when(transcript.pastCacheLifetime(5_000L, Duration.ofHours(1))).thenReturn(true);

    new PromptGate(sessions, words, transcript, config).answer("ABC-1", working, "go on");

    verify(sessions).relayUnderCold("ABC-1", "go on");
  }

  @Test
  void letsColdPromptThroughWhenNoFreshSessionStarted() {
    when(transcript.pastCacheLifetime(5_000L, Duration.ofHours(1))).thenReturn(true);
    when(sessions.relayUnderCold("ABC-1", "go on")).thenReturn(false);

    String answered =
        new PromptGate(sessions, words, transcript, config).answer("ABC-1", idle, "go on");

    assertThat(answered).isEmpty();
    verify(words, never()).blockedPrompt(anyString());
  }

  @Test
  void letsPromptThroughWhenTheSessionHasSignedNothing() {
    TaskState unsigned = idle.withWork(w -> w.withSession(Session.defaults()));
    when(transcript.pastCacheLifetime(anyLong(), any())).thenReturn(true);

    String answered =
        new PromptGate(sessions, words, transcript, config).answer("ABC-1", unsigned, "go on");

    assertThat(answered).isEmpty();
    verify(sessions, never()).relayUnderCold(anyString(), anyString());
  }

  @Test
  void letsColdPromptThroughWhenItCouldNotBeRelayed() {
    when(transcript.pastCacheLifetime(5_000L, Duration.ofHours(1))).thenReturn(true);
    doThrow(new IllegalStateException("tmux down")).when(sessions).relayUnderCold("ABC-1", "go on");

    String answered =
        new PromptGate(sessions, words, transcript, config).answer("ABC-1", idle, "go on");

    assertThat(answered).isEmpty();
    verify(words, never()).blockedPrompt(anyString());
  }

  @Test
  void letsPromptThroughWhenNoTaskOwnsTheWorktree() {
    String answered =
        new PromptGate(sessions, words, transcript, config).answer("ABC-1", null, "go on");

    assertThat(answered).isEmpty();
    verify(sessions, never()).relayUnderCold(anyString(), anyString());
  }

  @Test
  void letsPromptThroughWhileTheSessionIsWithinItsCacheLifetime() {
    when(transcript.pastCacheLifetime(5_000L, Duration.ofHours(1))).thenReturn(false);

    String answered =
        new PromptGate(sessions, words, transcript, config).answer("ABC-1", idle, "go on");

    assertThat(answered).isEmpty();
    verify(sessions, never()).relayUnderCold(anyString(), anyString());
  }

  @ParameterizedTest
  @ValueSource(strings = {"/compact", "/clear", "look at [Image #1] please"})
  void letsSlashCommandOrPastedImageThroughEvenInColdSession(String typed) {
    when(transcript.pastCacheLifetime(5_000L, Duration.ofHours(1))).thenReturn(true);

    String answered =
        new PromptGate(sessions, words, transcript, config).answer("ABC-1", idle, typed);

    assertThat(answered).isEmpty();
    verify(sessions, never()).relayUnderCold(anyString(), anyString());
  }
}
