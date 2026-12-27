package dev.jagt.orchestrator.notify.channel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BackoffTest {

  @ParameterizedTest
  @CsvSource({"0,10", "1,20", "2,30", "3,30"})
  void waitsTenThenTwentyThenThirtySecondsAfterEveryFailedTry(int attempt, long seconds) {
    assertThat(Backoff.seconds(attempt)).isEqualTo(seconds);
  }
}
