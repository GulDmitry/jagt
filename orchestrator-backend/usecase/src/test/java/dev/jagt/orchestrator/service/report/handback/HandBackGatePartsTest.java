package dev.jagt.orchestrator.service.report.handback;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.service.HandBackDue;
import dev.jagt.orchestrator.service.PartSessions;
import dev.jagt.orchestrator.service.delivery.JagtDeliveries;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HandBackGatePartsTest {

  private final PartSessions parts = mock(PartSessions.class);

  @TempDir private Path root;

  private HandBackGate gate;

  @BeforeEach
  void gateOverTaskOfParts() {
    gate =
        new HandBackGate(
            stateService().withRoot(root).build(),
            mock(HandBackDue.class),
            mock(ProtectedHandBack.class),
            parts,
            mock(JagtDeliveries.class));
  }

  @Test
  void answersPartHandBackWhileOtherPartsRun() {
    when(parts.holds("ABC-1", "p1")).thenReturn(true);
    when(parts.ended("ABC-1", "p1")).thenReturn(false);
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of())
            .withRequest(new AgentStatusMessage.Request(null, Map.of(), "p1", Map.of()));

    assertThat(gate.partEnded(handBack, "ABC-1"))
        .hasValueSatisfying(answer -> assertThat(answer).startsWith("Part p1 ended"));
  }

  @Test
  void letsTheHandBackLandOnceTheLastPartEnded() {
    when(parts.holds("ABC-1", "p2")).thenReturn(true);
    when(parts.ended("ABC-1", "p2")).thenReturn(true);
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of())
            .withRequest(new AgentStatusMessage.Request(null, Map.of(), "p2", Map.of()));

    assertThat(gate.partEnded(handBack, "ABC-1")).isEmpty();
  }

  @Test
  void endsNoPartForHandBackNamingPartTheTaskLacks() {
    when(parts.holds("ABC-1", "p9")).thenReturn(false);
    AgentStatusMessage handBack =
        new AgentStatusMessage("REVIEW_PENDING", "done", null, null, Map.of())
            .withRequest(new AgentStatusMessage.Request(null, Map.of(), "p9", Map.of()));

    assertThat(gate.partEnded(handBack, "ABC-1")).isEmpty();
    verify(parts, never()).ended(any(), any());
  }

  @Test
  void endsNoPartForProgressReportOfPart() {
    AgentStatusMessage progress =
        new AgentStatusMessage("IN_PROGRESS", "going", null, null, Map.of())
            .withRequest(new AgentStatusMessage.Request(null, Map.of(), "p1", Map.of()));

    assertThat(gate.partEnded(progress, "ABC-1")).isEmpty();
    verify(parts, never()).ended(any(), any());
  }
}
