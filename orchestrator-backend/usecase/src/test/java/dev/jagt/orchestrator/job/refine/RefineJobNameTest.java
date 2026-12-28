package dev.jagt.orchestrator.job.refine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

class RefineJobNameTest {

  private final RefineJob job =
      new RefineJob(
          mock(RefineSettings.class),
          mock(RefineRun.class),
          mock(RefineProposals.class),
          mock(RequestSettling.class),
          mock(RequestProposer.class));

  @Test
  void theJobIsKnownByItsConfigKey() {
    assertThat(job.id()).isEqualTo("refine");
  }

  @Test
  void theJobIsDescribedOnTheBoard() {
    assertThat(job.describe()).isNotBlank();
  }
}
