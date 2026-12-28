package dev.jagt.orchestrator.service.delivery;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JagtDeliveriesTest {

  private final PushClearance clearance = mock(PushClearance.class);
  private final BranchPublication publication = mock(BranchPublication.class);
  private final CodeHost host = mock(CodeHost.class);
  private final RequestTexts texts = mock(RequestTexts.class);
  private final RequestDraft draft = new RequestDraft("ABC-42", "main", "Fix it", "Fix it");

  @TempDir private Path root;

  private JagtDeliveries deliveries;

  @BeforeEach
  void taskInProgress() {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    deliveries = new JagtDeliveries(state, clearance, publication, host, texts);
    when(publication.carries(any(), any())).thenReturn(true);
    when(publication.publish("proj", "/wt", "ABC-42")).thenReturn("git@host:acme/shop.git");
    when(texts.draft(any(), anyString(), anyString(), anyString())).thenReturn(draft);
  }

  @Test
  @Tag("scenario:git/ship-by-jagt")
  void linksTheRequestJagtOpenedWhereTheProjectShipsByJagt() {
    when(clearance.jagtPushes(any(), eq("proj"))).thenReturn(true);
    when(host.openRequest("proj", "git@host:acme/shop.git", draft))
        .thenReturn(new Answer<>(Optional.of("https://host/mr/7"), TokenUsage.NONE));
    AgentStatusMessage said = new AgentStatusMessage("CI_POLLING", "shipped", null, null, Map.of());

    AgentStatusMessage delivered = deliveries.delivered(said, "ABC-42");

    assertThat(delivered.request().reviewRequests())
        .containsExactly(Map.entry("proj", "https://host/mr/7"));
  }

  @Test
  void leavesTheReportAsItIsWhereTheSessionShips() {
    when(clearance.jagtPushes(any(), eq("proj"))).thenReturn(false);
    AgentStatusMessage said =
        new AgentStatusMessage("CI_POLLING", "shipped", null, "https://host/mr/1", Map.of());

    assertThat(deliveries.delivered(said, "ABC-42")).isSameAs(said);
  }

  @Test
  void leavesReportsOtherThanCiPollingAlone() {
    AgentStatusMessage said =
        new AgentStatusMessage("IN_PROGRESS", "working", null, null, Map.of());

    assertThat(deliveries.delivered(said, "ABC-42")).isSameAs(said);
    verifyNoInteractions(host, publication);
  }

  @Test
  @Tag("scenario:git/ship-by-jagt")
  void refusesTheReportWhereTheHostAnswersWithBlankAddress() {
    when(clearance.jagtPushes(any(), eq("proj"))).thenReturn(true);
    when(host.openRequest(anyString(), anyString(), any()))
        .thenReturn(new Answer<>(Optional.of(" "), TokenUsage.NONE));
    AgentStatusMessage said = new AgentStatusMessage("CI_POLLING", "shipped", null, null, Map.of());

    assertThatThrownBy(() -> deliveries.delivered(said, "ABC-42"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("the host opens none");
  }

  @Test
  @Tag("scenario:git/ship-by-jagt")
  void refusesTheReportWithTheHostsWordsWhereTheHostOpensNoRequest() {
    when(clearance.jagtPushes(any(), eq("proj"))).thenReturn(true);
    when(host.openRequest(anyString(), anyString(), any()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "403 forbidden"));
    AgentStatusMessage said = new AgentStatusMessage("CI_POLLING", "shipped", null, null, Map.of());

    assertThatThrownBy(() -> deliveries.delivered(said, "ABC-42"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("403 forbidden");
  }
}
