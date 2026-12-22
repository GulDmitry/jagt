package dev.jagt.gradle.quick;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class QuickRunTest {

  @Test
  void isOffWhenThePropertyIsNotSet() {
    assertThat(QuickRun.isOn(null)).isFalse();
  }

  @Test
  void isOffWhenThePropertyIsFalse() {
    assertThat(QuickRun.isOn("false")).isFalse();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "true", "1"})
  void isOnWhenThePropertyHasAnyOtherValue(String property) {
    assertThat(QuickRun.isOn(property)).isTrue();
  }
}
