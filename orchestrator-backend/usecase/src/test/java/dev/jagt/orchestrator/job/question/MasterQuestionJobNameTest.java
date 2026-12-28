package dev.jagt.orchestrator.job.question;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import org.junit.jupiter.api.Test;

class MasterQuestionJobNameTest {

  private final MasterQuestionJob job =
      new MasterQuestionJob(
          mock(StateService.class),
          mock(ConfigService.class),
          mock(MasterQuestionReaction.class),
          mock(MasterQuestionReplies.class),
          mock(MasterAsker.class));

  @Test
  void theJobIsKnownByItsConfigKey() {
    assertThat(job.id()).isEqualTo("master-answer");
  }

  @Test
  void theJobIsDescribedOnTheBoard() {
    assertThat(job.describe()).isNotBlank();
  }
}
