package dev.jagt.orchestrator.adapter.tracker;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.testing.FakeTrackerWorkflow;

class JiraWorkflowFakeContractTest extends JiraWorkflowContractTest {

  private final TrackerWorkflow workflow = new FakeTrackerWorkflow("In Progress", "Done");

  @Override
  TrackerWorkflow workflow() {
    return workflow;
  }

  @Override
  TicketFacts itemAt(String status) {
    return TicketFacts.defaults().withTrackerStatus(status);
  }
}
