package dev.jagt.orchestrator.port.agent.role;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AgentTranscriptTest {

  private final AgentTranscript transcript = _ -> new Reading.Gone<>();

  @Test
  void readsNothingTheHumanTypedWhereTheRuntimeCannot() {
    assertThat(transcript.readsWhatTheHumanTyped()).isFalse();
    assertThat(transcript.humanSaid(Path.of("/wt"), Set.of())).isEqualTo(new Reading.Gone<>());
    assertThat(transcript.sessionLogOf(Path.of("/wt"))).isEqualTo(new Reading.Gone<>());
    assertThat(transcript.conversationTail(Path.of("/wt"), 10, Set.of()))
        .isEqualTo(new Reading.Gone<>());
  }

  @Test
  void holdsNoPromptToBeTheHumansWhereItCannotReadTheRecord() {
    assertThat(transcript.humanExchangeOpen(Path.of("/wt"), Set.of()))
        .isEqualTo(new Reading.Gone<>());
  }
}
