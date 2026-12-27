package dev.jagt.orchestrator.job.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VerifyJobBeatsTest {

  @TempDir private Path root;

  @ParameterizedTest
  @ValueSource(longs = {0, 15})
  void runOfCommandsAndProbesEachTakingMostOfTheTimeoutIsNotTakenForSilent(long firstGap) {
    FakeClock clock = new FakeClock();
    Verification verification = mock(Verification.class);
    when(verification.failures(any(), any()))
        .thenAnswer(call -> {
          Runnable beforeEach = call.getArgument(1);
          clock.advance(Duration.ofMinutes(firstGap));
          beforeEach.run();
          clock.advance(Duration.ofMinutes(15));
          beforeEach.run();
          clock.advance(Duration.ofMinutes(15));
          return List.of();
        });
    when(verification.probed(any(), any(), any()))
        .thenAnswer(call -> {
          Runnable beforeEach = call.getArgument(2);
          beforeEach.run();
          clock.advance(Duration.ofMinutes(15));
          beforeEach.run();
          clock.advance(Duration.ofMinutes(15));
          return List.of();
        });

    Decision decided = VerifyBeatsModel.decisionAfterTheRunOf(root, clock, verification);

    assertThat(decided).isEqualTo(new Decision.Stay());
  }
}
