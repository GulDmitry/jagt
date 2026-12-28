package dev.jagt.orchestrator.port.codehost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class PushedTipsTest {

  private final JsonMapper mapper = JsonMapper.builder().build();

  @ParameterizedTest
  @ValueSource(strings = {"a1b2", "api=a1b2", "api=a1b2,web=09ff"})
  void takesEachProjectCommitPairOfHex(String text) {
    assertThat(new PushedTips(text).value()).isEqualTo(text);
  }

  @ParameterizedTest
  @ValueSource(strings = {"t1", "api=XYZ", "api=a1b2,", "api=a1b2 web=09ff", "api=", "A1B2"})
  void refusesWhatIsNotHexCommits(String text) {
    assertThatThrownBy(() -> new PushedTips(text)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void isUnreadWhereTheReadNamedNoCommit() {
    assertThat(new PushedTips("").unread()).isTrue();
    assertThat(new PushedTips("api=a1b2").unread()).isFalse();
  }

  @Test
  void writesAsThePlainStringAndReadsItBack() {
    PushedTips tips = new PushedTips("api=a1b2");

    String json = mapper.writeValueAsString(tips);

    assertThat(json).isEqualTo("\"api=a1b2\"");
    assertThat(mapper.readValue(json, PushedTips.class)).isEqualTo(tips);
  }
}
