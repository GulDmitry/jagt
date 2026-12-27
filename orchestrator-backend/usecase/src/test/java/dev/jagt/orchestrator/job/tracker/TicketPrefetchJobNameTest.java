package dev.jagt.orchestrator.job.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import org.junit.jupiter.api.Test;

class TicketPrefetchJobNameTest {

  private final TicketPrefetchJob job =
      new TicketPrefetchJob(mock(ConfigService.class), mock(TicketTexts.class));

  @Test
  void theJobIsKnownByItsConfigKey() {
    assertThat(job.id()).isEqualTo("ticket-prefetch");
  }

  @Test
  void theJobIsDescribedOnTheBoard() {
    assertThat(job.describe()).isNotBlank();
  }
}
