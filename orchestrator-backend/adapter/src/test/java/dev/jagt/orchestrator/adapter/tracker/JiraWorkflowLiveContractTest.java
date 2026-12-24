package dev.jagt.orchestrator.adapter.tracker;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.ticket.TicketFacts;

class JiraWorkflowLiveContractTest extends JiraWorkflowContractTest {

  private final ConfigService configService =
      mock(
          ConfigService.class,
          _ ->
              ConfigFile.defaults()
                  .withTracker(
                      TrackerConfig.defaults()
                          .withWorkflow("jira")
                          .withAssignee("jdoe")
                          .withStartStatus("In Progress")
                          .withDoneStatus("Done")));
  private final TrackerWorkflow workflow = new JiraWorkflow(configService);

  @Override
  TrackerWorkflow workflow() {
    return workflow;
  }

  @Override
  TicketFacts itemAt(String status) {
    return TicketFacts.defaults().withTrackerStatus(status).withAssignee("jdoe");
  }
}
