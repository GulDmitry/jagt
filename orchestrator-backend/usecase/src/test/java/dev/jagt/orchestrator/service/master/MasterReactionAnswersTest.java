package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.ConfigFile;
import java.util.List;
import org.junit.jupiter.api.Test;

class MasterReactionAnswersTest {

  @Test
  void answersWhereTheHumanDidNotKeepTheAnswer() {
    boolean answers =
        MasterReaction.answers(
            new ConfigFile.ArbiterConfig("act", null, null, List.of("scope"), null));

    assertThat(answers).isTrue();
  }

  @Test
  void answersNothingWhereTheHumanKeepsTheAnswer() {
    ConfigFile.ArbiterConfig kept =
        new ConfigFile.ArbiterConfig("act", null, null, List.of("answer"), null);

    boolean answers = MasterReaction.answers(kept);

    assertThat(answers).isFalse();
  }
}
