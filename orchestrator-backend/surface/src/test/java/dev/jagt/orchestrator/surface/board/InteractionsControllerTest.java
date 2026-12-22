package dev.jagt.orchestrator.surface.board;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.service.journal.PressLog;
import dev.jagt.orchestrator.service.journal.PressLog.Interaction;
import dev.jagt.orchestrator.testing.FakeClock;
import java.util.List;
import org.junit.jupiter.api.Test;

class InteractionsControllerTest {

  private final PressLog presses = mock(PressLog.class);

  @Test
  void recordsTheBatchOfPressesThePageSent() {
    List<Interaction> sent = List.of(new Interaction(1_000L, "verb:ship", "REVIEW_PENDING"));

    new InteractionsController(presses, new FakeClock())
        .record(new InteractionsController.Batch(sent));

    verify(presses).record(eq(sent), anyLong());
  }

  @Test
  void recordsAnEmptyBatchForBodyCarryingNoPresses() {
    new InteractionsController(presses, new FakeClock())
        .record(new InteractionsController.Batch(List.of()));

    verify(presses).record(eq(List.of()), anyLong());
  }
}
