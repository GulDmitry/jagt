package dev.jagt.orchestrator.job.session.held;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.service.launch.pending.PendingStarts;
import org.junit.jupiter.api.Test;

class HeldStartsNameTest {

  private final HeldStarts job =
      new HeldStarts(mock(PendingStarts.class), mock(StartGate.class), mock(HeldStartResume.class));

  @Test
  void theJobIsKnownByItsConfigKey() {
    assertThat(job.id()).isEqualTo("held-starts");
  }

  @Test
  void theJobIsDescribedOnTheBoard() {
    assertThat(job.describe()).isNotBlank();
  }
}
