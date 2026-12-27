package dev.jagt.orchestrator.job.verdict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import org.junit.jupiter.api.Test;

class MasterAnswerJobNameTest {

  private final MasterAnswerJob job =
      new MasterAnswerJob(
          mock(StateService.class),
          mock(ConfigService.class),
          mock(MasterAsker.class),
          mock(MasterAnswers.class),
          mock(TaskTurns.class));

  @Test
  void theJobIsKnownByItsConfigKey() {
    assertThat(job.id()).isEqualTo("master-answer");
  }

  @Test
  void theJobIsDescribedOnTheBoard() {
    assertThat(job.describe()).isNotBlank();
  }
}
