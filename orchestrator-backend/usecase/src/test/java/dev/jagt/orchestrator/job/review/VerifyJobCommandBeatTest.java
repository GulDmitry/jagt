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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VerifyJobCommandBeatTest {

  @TempDir private Path root;

  @Test
  void aCommandRunBeatingBetweenItsCommandsIsNotTakenForSilent() {
    FakeClock clock = new FakeClock();
    Verification verification = mock(Verification.class);
    when(verification.failures(any(), any()))
        .thenAnswer(call -> {
          Runnable beforeEach = call.getArgument(1);
          clock.advance(Duration.ofMinutes(15));
          beforeEach.run();
          clock.advance(Duration.ofMinutes(15));
          return List.of();
        });

    Decision decided = VerifyBeatsModel.decisionAfterTheRunOf(root, clock, verification);

    assertThat(decided).isEqualTo(new Decision.Stay());
  }
}
