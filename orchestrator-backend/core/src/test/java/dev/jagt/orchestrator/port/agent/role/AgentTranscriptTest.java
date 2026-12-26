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
    assertThat(transcript.humanSaid(Path.of("/wt"), Set.of())).isEmpty();
  }

  @Test
  void holdsNoPromptToBeTheHumansWhereItCannotReadTheRecord() {
    assertThat(transcript.humanExchangeOpen(Path.of("/wt"), Set.of()))
        .isEqualTo(new Reading.Gone<>());
  }
}
