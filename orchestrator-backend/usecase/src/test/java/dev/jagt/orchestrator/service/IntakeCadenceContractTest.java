package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;

abstract class IntakeCadenceContractTest {

  abstract IntakeCadence cadence() throws IOException;

  @Test
  void intakePollsEveryPositiveNumberOfMinutes() throws IOException {
    assertThat(cadence().everyMinutes()).isPositive();
  }

  @Test
  void intakeAnswersTheSameWhenAskedTwice() throws IOException {
    IntakeCadence cadence = cadence();

    assertThat(cadence.everyMinutes()).isEqualTo(cadence.everyMinutes());
  }
}
