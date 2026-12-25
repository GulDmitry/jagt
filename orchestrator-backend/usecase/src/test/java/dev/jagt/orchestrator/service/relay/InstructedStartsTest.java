package dev.jagt.orchestrator.service.relay;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.service.AgentSessions;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class InstructedStartsTest {

  private final AgentSessions sessions = mock(AgentSessions.class);
  private final InstructionWriter writer = mock(InstructionWriter.class);

  @Test
  @Tag("scenario:instruction-ledger/a-session-takes-what-it-was-told-to-read")
  void rendersTheFileBeforeTheSessionStartsAndMarksItReadOnlyAfter() {
    InstructedStarts starts = new InstructedStarts(sessions, writer);

    starts.start("ABC-42", "a1", Path.of("/ABC-42-demo"), LaunchMode.WORK);

    InOrder order = inOrder(writer, sessions);
    order.verify(writer).render("ABC-42");
    order.verify(sessions).startAgent("ABC-42", "a1", Path.of("/ABC-42-demo"), LaunchMode.WORK);
    order.verify(writer).told("ABC-42");
  }
}
