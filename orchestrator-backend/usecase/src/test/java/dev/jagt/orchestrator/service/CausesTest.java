package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CausesTest {

  @Test
  void failureWithBlankMessageIsNamedByItsType() {
    String cause = Causes.of(new IllegalStateException(" "));

    assertThat(cause).isEqualTo("IllegalStateException");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "none", "None."})
  void causeThatSaysNothingIsReportedAsUnnamed(String said) {
    assertThat(Causes.named(said)).isEqualTo("no cause was reported");
  }

  @Test
  void causeThatNamesTheFailureIsKept() {
    assertThat(Causes.named("the review stopped")).isEqualTo("the review stopped");
  }
}
