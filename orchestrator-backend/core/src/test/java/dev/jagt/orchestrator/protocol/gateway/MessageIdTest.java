package dev.jagt.orchestrator.protocol.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MessageIdTest {

  @ParameterizedTest
  @ValueSource(
      strings = {"", "a b", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
  void refusesBlankSpacedOrLongText(String text) {
    assertThatThrownBy(() -> new MessageId(text)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void keepsValidText() {
    assertThat(new MessageId("m-1").value()).isEqualTo("m-1");
  }

  @Test
  void keepsTextOfSixtyFourCharacters() {
    String text = "a".repeat(64);

    assertThat(new MessageId(text).value()).isEqualTo(text);
  }
}
