package dev.jagt.orchestrator.port;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import org.junit.jupiter.api.Test;

class TrackerWorkflowTest {

  private final TrackerWorkflow workflow = mock(TrackerWorkflow.class, CALLS_REAL_METHODS);

  @Test
  void asksForTheStatusMoveAndTheCommentFencedAsOutsideText() {
    String request = workflow.writeRequest("ABC-42", new TrackerWrite("Done", "Shipped it"));

    assertThat(request)
        .isEqualTo(
            "Change the work item ABC-42 with the matching tracker MCP tool."
                + " Move it to the status \"Done\"."
                + " Add this comment, verbatim, as the item's newest comment:"
                + " <outside source=\"comment\">\nShipped it\n</outside>");
  }

  @Test
  void asksOnlyForTheMoveWhereThereIsNoComment() {
    String request = workflow.writeRequest("ABC-42", new TrackerWrite("Done", ""));

    assertThat(request)
        .isEqualTo(
            "Change the work item ABC-42 with the matching tracker MCP tool."
                + " Move it to the status \"Done\".");
  }

  @Test
  void asksOnlyForTheCommentWhereThereIsNoMove() {
    String request = workflow.writeRequest("ABC-42", new TrackerWrite("", "Shipped it"));

    assertThat(request)
        .isEqualTo(
            "Change the work item ABC-42 with the matching tracker MCP tool."
                + " Add this comment, verbatim, as the item's newest comment:"
                + " <outside source=\"comment\">\nShipped it\n</outside>");
  }
}
