package dev.jagt.orchestrator.protocol.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CaseIdTest {

  @ParameterizedTest
  @ValueSource(strings = {"Human-Keys", "human_keys", "-x"})
  void refusesNonKebabText(String text) {
    assertThatThrownBy(() -> new CaseId(text)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void keepsKebabText() {
    assertThat(new CaseId("human-keys").value()).isEqualTo("human-keys");
  }
}
