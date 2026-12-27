package dev.jagt.orchestrator.job.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import org.junit.jupiter.api.Test;

class VerifyJobNameTest {

  private final VerifyJob job =
      new VerifyJob(
          mock(StateService.class),
          mock(Verification.class),
          mock(AgentStatusReports.class),
          mock(VerifyRounds.class),
          mock(TaskStacks.class));

  @Test
  void theJobIsKnownByItsConfigKey() {
    assertThat(job.id()).isEqualTo("verify");
  }

  @Test
  void theJobIsDescribedOnTheBoard() {
    assertThat(job.describe()).isNotBlank();
  }
}
