package dev.jagt.orchestrator.e2e;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.port.agent.mcp.McpVerdict;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.observe.Billed;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * A read no test stubbed is the unavailable read production gives, never a mock's null failure; the
 * CLI's MCP health names no server.
 */
final class FakeAssistantDefaults implements BeforeEachCallback {

  @Override
  public void beforeEach(ExtensionContext context) {
    ApplicationContext beans = SpringExtension.getApplicationContext(context);
    McpHealth health = beans.getBean(McpHealth.class);
    when(health.verdict()).thenReturn(McpVerdict.noneNamed());
    when(health.verdictNow()).thenReturn(McpVerdict.noneNamed());
    Assistants assistants = beans.getBean(Assistants.class);
    if (!mockingDetails(assistants.codeHost()).isMock()) {
      return;
    }
    when(assistants.codeHost().readReview(any())).thenReturn(Billed.unreadable());
    when(assistants.codeHost().readMergeRequest(any())).thenReturn(Billed.unreadable());
    when(assistants.tracker().readTicket(any(), any())).thenReturn(Billed.unreadable());
    when(assistants.tracker().readTicketText(any())).thenReturn(Billed.unreadable());
    when(assistants.tracker().findCandidates(any())).thenReturn(Billed.unreadable());
    when(assistants.routing().routeProject(any(), any())).thenReturn(Answer.unavailable());
    when(assistants.routing().staleRule(any(), any(), any())).thenReturn(Answer.unavailable());
    when(assistants.routing().sameRules(any(), any())).thenReturn(Answer.unavailable());
    when(assistants.reviewer().review(any())).thenReturn(Answer.unavailable());
  }
}
