package dev.jagt.orchestrator.port.assistant;

import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.List;
import org.junit.jupiter.api.Test;

class TrackerAssistantTest {

  @Test
  void readsTicketWithNoCorrectionsUnlessTheCallerHadSome() {
    TrackerAssistant tracker = mock(TrackerAssistant.class);
    doCallRealMethod().when(tracker).readTicket("ABC-42");

    tracker.readTicket("ABC-42");

    verify(tracker).readTicket("ABC-42", List.of());
  }
}
