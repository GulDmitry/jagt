package dev.jagt.orchestrator.adapter.agent.role;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ScriptedTranscriptTest {

  @Test
  void hearsNothingFromScriptedSessionAndKnowsOfNoActivity() {
    var transcript = new ScriptedTranscript();

    assertThat(transcript.humanSaid(Path.of("/w/task"), Set.of()))
        .isEqualTo(new Reading.Read<>(List.of()));
    assertThat(transcript.readsWhatTheHumanTyped()).isTrue();
    assertThat(transcript.lastSessionActivity(Path.of("/w/task"))).isEqualTo(new Reading.Gone<>());
  }
}
